package io.github.gumitrio.backend.order.controller;

import io.github.gumitrio.backend.common.dto.PageResponse;
import io.github.gumitrio.backend.common.security.LoginMember;
import io.github.gumitrio.backend.order.domain.OrderStatus;
import io.github.gumitrio.backend.order.dto.OrderCreateRequest;
import io.github.gumitrio.backend.order.dto.OrderCreateResponse;
import io.github.gumitrio.backend.order.dto.OrderDetailResponse;
import io.github.gumitrio.backend.order.dto.OrderSummaryResponse;
import io.github.gumitrio.backend.order.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<OrderCreateResponse> createOrder(@LoginMember Long memberId, @Valid @RequestBody OrderCreateRequest request) {
        OrderCreateResponse response = orderService.createOrder(memberId, request);
        return ResponseEntity.created(URI.create("/api/orders/" + response.orderId())).body(response);
    }

    @GetMapping
    public PageResponse<OrderSummaryResponse> getMyOrders(@LoginMember Long memberId, @RequestParam(required = false) OrderStatus status, @PageableDefault(size = 20, sort = "orderDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return orderService.findMyOrders(memberId, status, pageable);
    }

    @GetMapping("/{orderId}")
    public OrderDetailResponse getOrder(@LoginMember Long memberId, @PathVariable Long orderId) {
        return orderService.findOrder(memberId, orderId);
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<Void> cancelOrder(@LoginMember Long memberId, Authentication authentication, @PathVariable Long orderId) {
        orderService.cancelOrder(memberId, isAdmin(authentication), orderId);
        return ResponseEntity.ok().build();
    }

    // 관리자는 남의 주문도 취소할 수 있으므로 본인 확인을 건너뛴다
    private boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
