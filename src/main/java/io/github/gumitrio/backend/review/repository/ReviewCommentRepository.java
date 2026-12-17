package io.github.gumitrio.backend.review.repository;

import io.github.gumitrio.backend.review.domain.ReviewComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/// # 후기 댓글 저장소
public interface ReviewCommentRepository extends JpaRepository<ReviewComment, Long> {
    /// # 후기별 댓글 수
    ///
    /// 후기 ID 여러 개를 받아 후기별 댓글 수를 쿼리 한 번으로 셈
    /// 댓글이 없는 후기는 결과에 아예 안 나옴
    @Query("""
            select c.review.id as reviewId, count(c) as commentCount
              from ReviewComment c
             where c.review.id in :reviewIds
             group by c.review.id
            """)
    List<CommentCount> countByReviewIds(@Param("reviewIds") Collection<Long> reviewIds);

    /// 위 쿼리의 결과 한 줄. 쿼리의 `as reviewId`, `as commentCount`가 getter 이름과 맞아야 함
    interface CommentCount {
        Long getReviewId();

        long getCommentCount();
    }
}
