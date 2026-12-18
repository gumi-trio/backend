package io.github.gumitrio.backend.review.repository;

import io.github.gumitrio.backend.review.domain.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/// # 상품 후기 저장소
///
/// 구현 클래스는 따로 없고 Spring Data JPA가 실행할 때 만들어 줌
///
/// - `@Query`가 없으면 메서드 이름이 곧 쿼리라서 이름 규칙을 지켜야 함
/// - `@Query`가 있으면 적어 둔 쿼리가 실행되고 메서드 이름은 자유임
public interface ReviewRepository extends JpaRepository<Review, Long> {
    /// # 중복 후기 확인
    ///
    /// 이 회원이 이 상품에 쓴 후기가 이미 있는지 확인함
    ///
    /// 이름 규칙: `existsBy`(있는지 확인) + `MemberId` + `And` + `ItemId`
    /// 필드 이름과 다르게 쓰면 앱이 뜰 때 오류가 남
    boolean existsByMemberIdAndItemId(Long memberId, Long itemId);

    /// # 상품별 후기 목록
    ///
    /// 이름 규칙: `findBy` + `ItemId`. 정렬과 페이지는 `Pageable`로 받음
    /// 후기마다 작성자 조회 쿼리가 나가지 않도록 `@EntityGraph`로 같이 가져옴
    @EntityGraph(attributePaths = "member")
    Page<Review> findByItemId(Long itemId, Pageable pageable);

    /// # 구매 여부 확인
    ///
    /// 이 회원에게 이 상품이 들어간 ORDER 상태 주문이 있는지 확인함
    /// 주문을 거쳐 회원까지 건너가는 조건이라 이름 규칙으로 못 만들어서 `@Query`로 적음
    @Query("""
            select count(oi) > 0
              from OrderItem oi
             where oi.order.member.id = :memberId
               and oi.item.id = :itemId
               and oi.order.status = io.github.gumitrio.backend.order.domain.OrderStatus.ORDER
            """)
    boolean existsOrderedItem(@Param("memberId") Long memberId, @Param("itemId") Long itemId);
}
