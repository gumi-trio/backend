package io.github.gumitrio.backend.review.service;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.dto.PageResponse;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.item.domain.Book;
import io.github.gumitrio.backend.item.repository.ItemRepository;
import io.github.gumitrio.backend.member.domain.Address;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import io.github.gumitrio.backend.order.domain.OrderStatus;
import io.github.gumitrio.backend.order.dto.AdminOrderResponse;
import io.github.gumitrio.backend.order.dto.OrderCreateRequest;
import io.github.gumitrio.backend.order.dto.OrderItemRequest;
import io.github.gumitrio.backend.order.service.OrderService;
import io.github.gumitrio.backend.review.domain.Review;
import io.github.gumitrio.backend.review.domain.ReviewComment;
import io.github.gumitrio.backend.review.dto.ReviewCreateRequest;
import io.github.gumitrio.backend.review.dto.ReviewResponse;
import io.github.gumitrio.backend.review.dto.ReviewSummaryResponse;
import io.github.gumitrio.backend.review.dto.ReviewUpdateRequest;
import io.github.gumitrio.backend.review.repository.ReviewCommentRepository;
import io.github.gumitrio.backend.review.repository.ReviewRepository;
import jakarta.persistence.EntityManager;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/// # 후기 서비스 테스트
///
/// 실제 DB에 붙어서 돌고, 테스트마다 트랜잭션을 롤백해서 데이터가 남지 않음
/// 전체 주문 조회(UC-12)도 같은 이슈라서 여기서 함께 확인함
@SpringBootTest
@Transactional
class ReviewServiceTest {

    private static final Pageable LATEST = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdAt"));

    @Autowired ReviewService reviewService;
    @Autowired OrderService orderService;
    @Autowired MemberRepository memberRepository;
    @Autowired ItemRepository itemRepository;
    @Autowired ReviewRepository reviewRepository;
    @Autowired ReviewCommentRepository reviewCommentRepository;
    @Autowired EntityManager em;

    @Test
    @DisplayName("상품을 주문한 회원은 후기를 쓸 수 있고 상세에서 조회된다")
    void createReview() {
        Member member = saveMember("구매자");
        Book book = saveBook();
        order(member, book);

        Long reviewId = reviewService.createReview(member.getId(), book.getId(), new ReviewCreateRequest(5, "좋아요")).reviewId();
        em.flush();
        em.clear();

        ReviewResponse response = reviewService.findReview(reviewId);
        assertThat(response.itemId()).isEqualTo(book.getId());
        assertThat(response.memberName()).isEqualTo("구매자");
        assertThat(response.rating()).isEqualTo(5);
        assertThat(response.content()).isEqualTo("좋아요");
    }

    @Test
    @DisplayName("주문하지 않은 상품에 후기를 쓰면 REVIEW_NOT_ALLOWED")
    void createReviewWithoutOrder() {
        Member member = saveMember("미구매자");
        Book book = saveBook();

        assertError(() -> reviewService.createReview(member.getId(), book.getId(), new ReviewCreateRequest(5, "좋아요")), ErrorCode.REVIEW_NOT_ALLOWED);
    }

    @Test
    @DisplayName("주문이 모두 취소된 회원이 후기를 쓰면 REVIEW_NOT_ALLOWED")
    void createReviewAfterCancel() {
        Member member = saveMember("취소자");
        Book book = saveBook();
        Long orderId = order(member, book);
        orderService.cancelOrder(member.getId(), false, orderId);

        assertError(() -> reviewService.createReview(member.getId(), book.getId(), new ReviewCreateRequest(5, "좋아요")), ErrorCode.REVIEW_NOT_ALLOWED);
    }

    @Test
    @DisplayName("같은 상품에 후기를 두 번 쓰면 DUPLICATE_REVIEW")
    void createDuplicateReview() {
        Member member = saveMember("구매자");
        Book book = saveBook();
        order(member, book);
        reviewService.createReview(member.getId(), book.getId(), new ReviewCreateRequest(5, "좋아요"));

        assertError(() -> reviewService.createReview(member.getId(), book.getId(), new ReviewCreateRequest(4, "또 써요")), ErrorCode.DUPLICATE_REVIEW);
    }

    @Test
    @DisplayName("없는 상품에 후기를 쓰거나 목록을 조회하면 ITEM_NOT_FOUND")
    void itemNotFound() {
        Member member = saveMember("구매자");

        assertError(() -> reviewService.createReview(member.getId(), Long.MAX_VALUE, new ReviewCreateRequest(5, "좋아요")), ErrorCode.ITEM_NOT_FOUND);
        assertError(() -> reviewService.findReviews(Long.MAX_VALUE, LATEST), ErrorCode.ITEM_NOT_FOUND);
    }

    @Test
    @DisplayName("후기 목록은 후기마다 실제 댓글 수를 담는다")
    void findReviewsWithCommentCount() {
        Member first = saveMember("첫째");
        Member second = saveMember("둘째");
        Book book = saveBook();
        Review commented = reviewRepository.save(new Review(first, book, 5, "댓글 있는 후기"));
        Review plain = reviewRepository.save(new Review(second, book, 3, "댓글 없는 후기"));
        reviewCommentRepository.save(new ReviewComment(commented, second, "댓글 1"));
        reviewCommentRepository.save(new ReviewComment(commented, first, "댓글 2"));
        em.flush();
        em.clear();

        PageResponse<ReviewSummaryResponse> response = reviewService.findReviews(book.getId(), LATEST);

        assertThat(response.totalElements()).isEqualTo(2);
        assertThat(response.content())
                .extracting(ReviewSummaryResponse::reviewId, ReviewSummaryResponse::memberName, ReviewSummaryResponse::commentCount)
                .containsExactlyInAnyOrder(tuple(commented.getId(), "첫째", 2L), tuple(plain.getId(), "둘째", 0L));
    }

    @Test
    @DisplayName("후기 수정은 보낸 필드만 바꾼다")
    void updateReviewPartially() {
        Member member = saveMember("작성자");
        Review review = reviewRepository.save(new Review(member, saveBook(), 5, "원래 내용"));

        reviewService.updateReview(member.getId(), review.getId(), new ReviewUpdateRequest(4, null));
        em.flush();
        em.clear();

        Review updated = reviewRepository.findById(review.getId()).orElseThrow();
        assertThat(updated.getRating()).isEqualTo(4);
        assertThat(updated.getContent()).isEqualTo("원래 내용");
    }

    @Test
    @DisplayName("남의 후기를 수정하거나 삭제하면 ACCESS_DENIED")
    void modifyOthersReview() {
        Member writer = saveMember("작성자");
        Member other = saveMember("다른 회원");
        Review review = reviewRepository.save(new Review(writer, saveBook(), 5, "내용"));

        assertError(() -> reviewService.updateReview(other.getId(), review.getId(), new ReviewUpdateRequest(1, null)), ErrorCode.ACCESS_DENIED);
        assertError(() -> reviewService.deleteReview(other.getId(), false, review.getId()), ErrorCode.ACCESS_DENIED);
    }

    @Test
    @DisplayName("없는 후기를 조회, 수정, 삭제하면 REVIEW_NOT_FOUND")
    void reviewNotFound() {
        Member member = saveMember("회원");

        assertError(() -> reviewService.findReview(Long.MAX_VALUE), ErrorCode.REVIEW_NOT_FOUND);
        assertError(() -> reviewService.updateReview(member.getId(), Long.MAX_VALUE, new ReviewUpdateRequest(1, null)), ErrorCode.REVIEW_NOT_FOUND);
        assertError(() -> reviewService.deleteReview(member.getId(), false, Long.MAX_VALUE), ErrorCode.REVIEW_NOT_FOUND);
    }

    @Test
    @DisplayName("후기를 지우면 달린 댓글도 지워진다")
    void deleteReviewWithComments() {
        Member writer = saveMember("작성자");
        Review review = reviewRepository.save(new Review(writer, saveBook(), 5, "내용"));
        ReviewComment comment = reviewCommentRepository.save(new ReviewComment(review, writer, "댓글"));
        em.flush();
        em.clear();

        reviewService.deleteReview(writer.getId(), false, review.getId());
        em.flush();
        em.clear();

        assertThat(reviewRepository.findById(review.getId())).isEmpty();
        assertThat(reviewCommentRepository.findById(comment.getId())).isEmpty();
    }

    @Test
    @DisplayName("관리자는 남의 후기를 삭제할 수 있다")
    void deleteReviewByAdmin() {
        Member writer = saveMember("작성자");
        Member admin = saveMember("관리자");
        Review review = reviewRepository.save(new Review(writer, saveBook(), 5, "내용"));

        reviewService.deleteReview(admin.getId(), true, review.getId());
        em.flush();
        em.clear();

        assertThat(reviewRepository.findById(review.getId())).isEmpty();
    }

    @Test
    @DisplayName("전체 주문 조회는 값이 있는 조건만 적용한다")
    void searchOrders() {
        String name = "검색" + UUID.randomUUID();
        Member member = saveMember(name);
        Member other = saveMember("무관" + UUID.randomUUID());
        Book book = saveBook();
        Long ordered = order(member, book);
        Long canceled = order(member, book);
        Long othersOrder = order(other, book);
        orderService.cancelOrder(member.getId(), false, canceled);
        em.flush();
        em.clear();

        Pageable latest = PageRequest.of(0, 100, Sort.by(Sort.Direction.DESC, "orderDate"));
        Pageable newest = PageRequest.of(0, 100, Sort.by(Sort.Direction.DESC, "id"));

        assertThat(orderService.searchOrders(name, null, latest).content())
                .extracting(AdminOrderResponse::orderId).containsExactlyInAnyOrder(ordered, canceled);
        assertThat(orderService.searchOrders(name, OrderStatus.CANCEL, latest).content())
                .extracting(AdminOrderResponse::orderId).containsExactly(canceled);
        assertThat(orderService.searchOrders(name.substring(2, 20), OrderStatus.ORDER, latest).content())
                .extracting(AdminOrderResponse::orderId, AdminOrderResponse::memberName)
                .containsExactly(tuple(ordered, name));
        assertThat(orderService.searchOrders(null, null, newest).content())
                .extracting(AdminOrderResponse::orderId).contains(ordered, canceled, othersOrder);
    }

    private void assertError(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(errorCode);
    }

    private Member saveMember(String name) {
        return memberRepository.save(Member.createLocal(
                UUID.randomUUID() + "@test.com", "pw", name, new Address("서울", "테헤란로 1", "06234")));
    }

    private Book saveBook() {
        return itemRepository.save(new Book("책", 20_000, 100, "저자", "isbn"));
    }

    private Long order(Member member, Book book) {
        return orderService.createOrder(member.getId(), new OrderCreateRequest(List.of(new OrderItemRequest(book.getId(), 1)), null)).orderId();
    }
}
