package io.github.gumitrio.backend.order.service;

import io.github.gumitrio.backend.item.domain.Book;
import io.github.gumitrio.backend.item.repository.ItemRepository;
import io.github.gumitrio.backend.member.domain.Address;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import io.github.gumitrio.backend.order.domain.OrderStatus;
import io.github.gumitrio.backend.order.dto.OrderCreateRequest;
import io.github.gumitrio.backend.order.dto.OrderCreateResponse;
import io.github.gumitrio.backend.order.dto.OrderItemRequest;
import io.github.gumitrio.backend.order.exception.PaymentFailedException;
import io.github.gumitrio.backend.order.repository.OrderRepository;
import io.github.gumitrio.backend.payment.client.PaymentClient;
import io.github.gumitrio.backend.payment.client.PaymentResult;
import io.github.gumitrio.backend.payment.domain.PaymentStatus;
import io.github.gumitrio.backend.payment.repository.PaymentRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Transactional
class OrderPaymentFailureTest {

    private static final int APPROVAL_LIMIT = 1_000_000;

    @TestConfiguration
    static class LimitedPaymentClientConfig {

        @Bean
        @Primary
        PaymentClient limitedPaymentClient() {
            return new PaymentClient() {
                @Override
                public PaymentResult pay(int amount) {
                    return amount > APPROVAL_LIMIT
                            ? PaymentResult.reject()
                            : PaymentResult.approve(UUID.randomUUID().toString());
                }

                @Override
                public void cancel(String transactionId) {
                }
            };
        }
    }

    @Autowired OrderService orderService;
    @Autowired MemberRepository memberRepository;
    @Autowired ItemRepository itemRepository;
    @Autowired OrderRepository orderRepository;
    @Autowired PaymentRepository paymentRepository;
    @Autowired EntityManager em;

    @Test
    @DisplayName("결제가 승인되면 ORDER 주문과 승인 내역이 저장되고 재고가 차감된다")
    void paymentApproved() {
        Member member = saveMember();
        Book book = itemRepository.save(new Book("책", 20_000, 100, "저자", "isbn"));

        OrderCreateResponse response = orderService.createOrder(member.getId(), orderOf(book, 50));
        em.flush();
        em.clear();

        assertThat(orderRepository.findById(response.orderId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.ORDER);
        assertThat(paymentRepository.findByOrderId(response.orderId()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.APPROVED);
        assertThat(itemRepository.findById(book.getId()).orElseThrow().getStockQuantity()).isEqualTo(50);
    }

    @Test
    @DisplayName("결제가 거절되면 재고를 복구하고 CANCEL 주문과 실패 내역을 남긴다")
    void paymentRejected() {
        Member member = saveMember();
        Book book = itemRepository.save(new Book("책", 20_000, 100, "저자", "isbn"));

        PaymentFailedException exception = assertThrows(PaymentFailedException.class,
                () -> orderService.createOrder(member.getId(), orderOf(book, 51)));
        em.flush();
        em.clear();

        assertThat(orderRepository.findById(exception.getOrderId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCEL);
        assertThat(paymentRepository.findByOrderId(exception.getOrderId()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(itemRepository.findById(book.getId()).orElseThrow().getStockQuantity()).isEqualTo(100);
    }

    private Member saveMember() {
        return memberRepository.save(Member.createLocal(
                UUID.randomUUID() + "@test.com", "pw", "tester", new Address("서울", "테헤란로 1", "06234")));
    }

    private OrderCreateRequest orderOf(Book book, int count) {
        return new OrderCreateRequest(List.of(new OrderItemRequest(book.getId(), count)), null);
    }
}
