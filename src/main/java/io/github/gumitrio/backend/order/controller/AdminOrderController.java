package io.github.gumitrio.backend.order.controller;

import io.github.gumitrio.backend.common.dto.PageResponse;
import io.github.gumitrio.backend.order.domain.OrderStatus;
import io.github.gumitrio.backend.order.dto.AdminOrderResponse;
import io.github.gumitrio.backend.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/// # 관리자 주문 API
///
/// 관리자만 쓰는 API라서 `OrderController`와 분리해 `/api/admin` 아래에 둠
/// 관리자 권한 검사는 여기서 하지 않고 통합 때 SecurityConfig의 URL 규칙으로 적용함
@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {
    private final OrderService orderService;

    /// # 전체 주문 조회
    ///
    /// `memberName`, `status`는 둘 다 선택임. 안 보내면 최신순 20개가 기본값임
    @GetMapping
    public PageResponse<AdminOrderResponse> getOrders(@RequestParam(required = false) String memberName, @RequestParam(required = false) OrderStatus status, @PageableDefault(size = 20, sort = "orderDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return orderService.searchOrders(memberName, status, pageable);
    }
}
