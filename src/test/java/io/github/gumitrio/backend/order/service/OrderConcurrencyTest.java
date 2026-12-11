package io.github.gumitrio.backend.order.service;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.item.domain.Book;
import io.github.gumitrio.backend.item.repository.ItemRepository;
import io.github.gumitrio.backend.member.domain.Address;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import io.github.gumitrio.backend.order.domain.Order;
import io.github.gumitrio.backend.order.domain.OrderStatus;
import io.github.gumitrio.backend.order.dto.OrderCreateRequest;
import io.github.gumitrio.backend.order.dto.OrderItemRequest;
import io.github.gumitrio.backend.order.repository.OrderRepository;
import io.github.gumitrio.backend.payment.domain.PaymentStatus;
import io.github.gumitrio.backend.payment.repository.PaymentRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * NFR-05: 동시에 주문해도 재고가 음수가 되지 않고, 같은 주문을 동시에 취소해도 재고는 한 번만 복구된다.
 * 여러 스레드가 각자 트랜잭션을 커밋해야 하므로 테스트 클래스에 @Transactional을 붙이지 않고, 만든 데이터는 직접 지운다.
 */
@SpringBootTest
class OrderConcurrencyTest {

    private static final int THREADS = 20;

    @Autowired OrderService orderService;
    @Autowired MemberRepository memberRepository;
    @Autowired ItemRepository itemRepository;
    @Autowired OrderRepository orderRepository;
    @Autowired PaymentRepository paymentRepository;
    @Autowired TransactionTemplate transactionTemplate;

    private final List<Long> memberIds = new ArrayList<>();
    private final List<Long> itemIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        transactionTemplate.executeWithoutResult(status -> {
            for (Long memberId : memberIds) {
                for (Order order : orderRepository.findByMemberId(memberId, Pageable.unpaged())) {
                    paymentRepository.findByOrderId(order.getId()).ifPresent(paymentRepository::delete);
                    orderRepository.delete(order);
                }
            }
            orderRepository.flush();
            itemRepository.deleteAllById(itemIds);
            memberRepository.deleteAllById(memberIds);
        });
    }

    @Test
    @DisplayName("같은 주문을 동시에 여러 번 취소하면 한 번만 성공하고 나머지는 409, 재고는 한 번만 복구된다")
    void cancelSameOrderConcurrently() throws Exception {
        Member member = saveMember();
        Book book = saveBook(10);
        Long orderId = orderService.createOrder(member.getId(), orderOf(book, 3)).orderId();

        List<Throwable> results = runConcurrently(() -> {
            orderService.cancelOrder(member.getId(), false, orderId);
            return null;
        });

        assertThat(results).filteredOn(r -> r == null).hasSize(1);
        assertThat(results).filteredOn(r -> r != null)
                .hasSize(THREADS - 1)
                .allSatisfy(r -> assertThat(r).isInstanceOf(BusinessException.class)
                        .extracting("errorCode").isEqualTo(ErrorCode.ALREADY_CANCELED));
        assertThat(itemRepository.findStockQuantityById(book.getId())).contains(10);
        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCEL);
        assertThat(paymentRepository.findByOrderId(orderId).orElseThrow().getStatus()).isEqualTo(PaymentStatus.CANCELED);
    }

    @Test
    @DisplayName("재고보다 많은 주문이 동시에 들어와도 재고만큼만 성공하고 재고는 음수가 되지 않는다")
    void orderConcurrentlyBeyondStock() throws Exception {
        int stock = 5;
        Member member = saveMember();
        Book book = saveBook(stock);

        List<Throwable> results = runConcurrently(() -> orderService.createOrder(member.getId(), orderOf(book, 1)));

        assertThat(results).filteredOn(r -> r == null).hasSize(stock);
        assertThat(results).filteredOn(r -> r != null)
                .hasSize(THREADS - stock)
                .allSatisfy(r -> assertThat(r).isInstanceOf(BusinessException.class)
                        .extracting("errorCode").isEqualTo(ErrorCode.NOT_ENOUGH_STOCK));
        assertThat(itemRepository.findStockQuantityById(book.getId())).contains(0);
        assertThat(orderRepository.findByMemberIdAndStatus(member.getId(), OrderStatus.ORDER,
                Pageable.unpaged()).getTotalElements()).isEqualTo(stock);
    }

    @Test
    @DisplayName("주문과 취소가 동시에 섞여도 재고와 ORDER 주문 수가 맞는다")
    void orderAndCancelConcurrently() throws Exception {
        int stock = 100;
        Member member = saveMember();
        Book book = saveBook(stock);
        List<Long> orderIds = new ArrayList<>();
        for (int i = 0; i < THREADS / 2; i++) {
            orderIds.add(orderService.createOrder(member.getId(), orderOf(book, 2)).orderId());
        }

        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (Long orderId : orderIds) {
            futures.add(executor.submit(() -> {
                start.await();
                orderService.cancelOrder(member.getId(), false, orderId);
                return null;
            }));
            futures.add(executor.submit(() -> {
                start.await();
                return orderService.createOrder(member.getId(), orderOf(book, 2));
            }));
        }
        start.countDown();
        for (Future<?> future : futures) future.get(30, TimeUnit.SECONDS);
        executor.shutdown();

        long ordered = orderRepository.findByMemberIdAndStatus(member.getId(), OrderStatus.ORDER,
                Pageable.unpaged()).getTotalElements();
        assertThat(ordered).isEqualTo(THREADS / 2);
        assertThat(itemRepository.findStockQuantityById(book.getId())).contains(stock - (int) ordered * 2);
    }

    // 모든 스레드를 래치로 한꺼번에 출발시키고, 각 작업의 예외(성공이면 null)를 모은다
    private List<Throwable> runConcurrently(Callable<?> task) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Throwable>> futures = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    task.call();
                    return null;
                } catch (Throwable t) {
                    return t;
                }
            }));
        }
        ready.await(10, TimeUnit.SECONDS);
        start.countDown();
        List<Throwable> results = new ArrayList<>();
        for (Future<Throwable> future : futures) results.add(future.get(30, TimeUnit.SECONDS));
        executor.shutdown();
        return results;
    }

    private Member saveMember() {
        Member member = memberRepository.save(Member.createLocal(
                UUID.randomUUID() + "@test.com", "pw", "tester", new Address("서울", "테헤란로 1", "06234")));
        memberIds.add(member.getId());
        return member;
    }

    private Book saveBook(int stock) {
        Book book = itemRepository.save(new Book("동시성 테스트 책", 10_000, stock, "저자", "isbn-concurrency"));
        itemIds.add(book.getId());
        return book;
    }

    private OrderCreateRequest orderOf(Book book, int count) {
        return new OrderCreateRequest(List.of(new OrderItemRequest(book.getId(), count)), null);
    }
}
