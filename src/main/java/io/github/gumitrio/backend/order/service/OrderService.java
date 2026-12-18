package io.github.gumitrio.backend.order.service;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.dto.PageResponse;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.item.domain.Item;
import io.github.gumitrio.backend.item.repository.ItemRepository;
import io.github.gumitrio.backend.member.domain.Address;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import io.github.gumitrio.backend.order.domain.Delivery;
import io.github.gumitrio.backend.order.domain.Order;
import io.github.gumitrio.backend.order.domain.OrderItem;
import io.github.gumitrio.backend.order.domain.OrderStatus;
import io.github.gumitrio.backend.order.dto.AddressDto;
import io.github.gumitrio.backend.order.dto.AdminOrderResponse;
import io.github.gumitrio.backend.order.dto.OrderCreateRequest;
import io.github.gumitrio.backend.order.dto.OrderCreateResponse;
import io.github.gumitrio.backend.order.dto.OrderDetailResponse;
import io.github.gumitrio.backend.order.dto.OrderItemRequest;
import io.github.gumitrio.backend.order.dto.OrderSummaryResponse;
import io.github.gumitrio.backend.order.exception.PaymentFailedException;
import io.github.gumitrio.backend.order.repository.OrderRepository;
import io.github.gumitrio.backend.payment.client.PaymentClient;
import io.github.gumitrio.backend.payment.client.PaymentResult;
import io.github.gumitrio.backend.payment.domain.Payment;
import io.github.gumitrio.backend.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final ItemRepository itemRepository;
    private final MemberRepository memberRepository;
    private final PaymentClient paymentClient;

    @Transactional(noRollbackFor = PaymentFailedException.class)
    public OrderCreateResponse createOrder(Long memberId, OrderCreateRequest request) {
        List<OrderItemRequest> itemRequests = request.items().stream().sorted(Comparator.comparing(OrderItemRequest::itemId)).toList();
        validateNoDuplicateItems(itemRequests);

        Member member = memberRepository.findById(memberId).orElseThrow(() -> new BusinessException(ErrorCode.INVALID_TOKEN));
        Delivery delivery = createDelivery(request.address(), member);

        List<OrderItem> orderItems = new ArrayList<>();
        for (OrderItemRequest itemRequest : itemRequests) {
            Item item = itemRepository.findById(itemRequest.itemId()).orElseThrow(() -> new BusinessException(ErrorCode.ITEM_NOT_FOUND));
            if (itemRepository.decreaseStock(item.getId(), itemRequest.count()) == 0)
                throw new BusinessException(ErrorCode.NOT_ENOUGH_STOCK);
            orderItems.add(OrderItem.create(item, itemRequest.count()));
        }

        Order order = orderRepository.save(Order.create(member, delivery, orderItems));

        PaymentResult result = paymentClient.pay(order.getTotalPrice());
        if (!result.approved()) {
            for (OrderItem orderItem : orderItems) {
                itemRepository.increaseStock(orderItem.getItem().getId(), orderItem.getCount());
            }
            order.cancel();
            paymentRepository.save(Payment.fail(order));
            throw new PaymentFailedException(order.getId());
        }

        Payment payment = paymentRepository.save(Payment.approve(order, result.transactionId()));
        return OrderCreateResponse.of(order, payment);
    }

    public PageResponse<OrderSummaryResponse> findMyOrders(Long memberId, OrderStatus status, Pageable pageable) {
        Page<Order> orders = status == null ? orderRepository.findByMemberId(memberId, pageable) : orderRepository.findByMemberIdAndStatus(memberId, status, pageable);
        return PageResponse.from(orders.map(OrderSummaryResponse::from));
    }

    /// # 전체 주문 조회 (관리자)
    ///
    /// 회원 이름(부분 일치)과 주문 상태로 검색함. 둘 다 선택이고 없으면 전체 주문이 나옴
    public PageResponse<AdminOrderResponse> searchOrders(String memberName, OrderStatus status, Pageable pageable) {
        String name = memberName == null ? "" : memberName.trim();
        return PageResponse.from(orderRepository.search(name, status, pageable).map(AdminOrderResponse::from));
    }

    public OrderDetailResponse findOrder(Long memberId, Long orderId) {
        Order order = orderRepository.findById(orderId).orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        if (!order.getMember().getId().equals(memberId)) throw new BusinessException(ErrorCode.ACCESS_DENIED);
        Payment payment = paymentRepository.findByOrderId(orderId).orElseThrow(() -> new IllegalStateException("결제 내역이 없는 주문입니다."));
        return OrderDetailResponse.of(order, payment);
    }

    @Transactional
    public void cancelOrder(Long memberId, boolean isAdmin, Long orderId) {
        Order order = orderRepository.findById(orderId).orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        if (!isAdmin && !order.getMember().getId().equals(memberId)) throw new BusinessException(ErrorCode.ACCESS_DENIED);

        // 조건부 UPDATE로 상태를 바꾼다. 바뀐 행이 0이면 이미 취소된 주문이다(동시에 취소한 다른 요청이 먼저 바꾼 경우 포함)
        if (orderRepository.cancelIfOrdered(orderId) == 0) throw new BusinessException(ErrorCode.ALREADY_CANCELED);

        // 재고 복구도 엔티티 변경 감지가 아니라 UPDATE 쿼리로 한다
        // 주문 생성과 같은 itemId 순서로 행 락을 잡아, 동시에 주문·취소할 때 데드락을 막는다
        order.getOrderItems().stream()
                .sorted(Comparator.comparing(orderItem -> orderItem.getItem().getId()))
                .forEach(orderItem -> itemRepository.increaseStock(orderItem.getItem().getId(), orderItem.getCount()));

        Payment payment = paymentRepository.findByOrderId(orderId).orElseThrow(() -> new IllegalStateException("결제 내역이 없는 주문입니다."));
        paymentClient.cancel(payment.getTransactionId());
        payment.cancel();
    }

    private void validateNoDuplicateItems(List<OrderItemRequest> itemRequests) {
        long distinctCount = itemRequests.stream().map(OrderItemRequest::itemId).distinct().count();
        if (distinctCount != itemRequests.size())
            throw new BusinessException(ErrorCode.INVALID_INPUT, "같은 상품을 두 번 주문할 수 없습니다.");
    }

    private Delivery createDelivery(AddressDto address, Member member) {
        if (address != null) return new Delivery(address.city(), address.street(), address.zipcode());
        Address memberAddress = member.getAddress();
        if (memberAddress == null) throw new BusinessException(ErrorCode.ADDRESS_REQUIRED);
        return new Delivery(memberAddress.getCity(), memberAddress.getStreet(), memberAddress.getZipcode());
    }
}
