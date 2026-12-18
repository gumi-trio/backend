package io.github.gumitrio.backend.review.domain;

import io.github.gumitrio.backend.item.domain.Item;
import io.github.gumitrio.backend.member.domain.Member;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/// # 상품 후기
///
/// `review` 테이블과 연결되는 엔티티. 한 회원은 상품마다 후기를 하나만 쓸 수 있음
///
/// - 유니크 `uk_review_member_item`: 같은 회원과 상품 조합의 중복 후기를 DB에서 막음
/// - 인덱스 `idx_review_item_date`: 상품별 후기를 최신순으로 조회할 때 씀
/// - 체크 `chk_review_rating`: 평점이 1~5를 벗어나면 DB가 거부함
@Entity
@Table(name = "review",
        uniqueConstraints = @UniqueConstraint(name = "uk_review_member_item", columnNames = {"member_id", "item_id"}),
        indexes = @Index(name = "idx_review_item_date", columnList = "item_id, created_at"),
        check = @CheckConstraint(name = "chk_review_rating", constraint = "rating BETWEEN 1 AND 5"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Review {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "review_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private Item item;

    @Column(nullable = false)
    private int rating;

    @Column(nullable = false, length = 1000)
    private String content;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public Review(Member member, Item item, int rating, String content) {
        validateRating(rating);
        this.member = member;
        this.item = item;
        this.rating = rating;
        this.content = content;
    }

    /// # 후기 수정
    ///
    /// `null`이 아닌 값만 바꿈. 평점은 1~5 범위를 다시 검사함
    public void update(Integer rating, String content) {
        if (rating != null) {
            validateRating(rating);
            this.rating = rating;
        }
        if (content != null) this.content = content;
    }

    private static void validateRating(int rating) {
        if (rating < 1 || rating > 5) throw new IllegalArgumentException("평점은 1 이상 5 이하여야 합니다.");
    }
}
