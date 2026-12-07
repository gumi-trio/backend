package io.github.gumitrio.backend.item.service;

import io.github.gumitrio.backend.common.constants.CacheNames;
import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.dto.PageResponse;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.item.domain.Album;
import io.github.gumitrio.backend.item.domain.Book;
import io.github.gumitrio.backend.item.domain.Item;
import io.github.gumitrio.backend.item.domain.Movie;
import io.github.gumitrio.backend.item.dto.*;
import io.github.gumitrio.backend.item.repository.ItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ItemService {
    private final ItemRepository itemRepository;
    private final ItemCacheReader itemCacheReader;

    //캐시된 페이지를 찾고 ID로 재고를 찾아 각항목을 덮어쓰고 다시 PageResponse를 만들어서 반환
    public PageResponse<ItemSummaryResponse> findItems(Pageable pageable) {
        PageResponse<ItemSummaryResponse> cached =
                itemCacheReader.findItems(pageable.getPageNumber(), pageable.getPageSize());
        List<Long> itemIds = cached.content().stream().map(ItemSummaryResponse::itemId).toList();

        //마지막 페이지 넘어서 요청하는 경우, IN 문법으로 오류를 피한다.
        Map<Long, Integer> stocks = itemIds.isEmpty()
                ? Map.of()
                : itemRepository.findStocksByIdIn(itemIds).stream()
                .collect(Collectors.toMap(ItemStock::itemId, ItemStock::stockQuantity));

        List<ItemSummaryResponse> content = cached.content().stream()
                .map(i -> i.withStockQuantity(stocks.getOrDefault(i.itemId(), 0)))
                .toList();

        return new PageResponse<>(content, cached.page(), cached.size(),
                cached.totalElements(), cached.totalPages());
    }

    //캐시 적중시 바로 반환, 캐시 미스 인 경우 findById로 값을 캐시에 저장한 후에 반환
    public ItemResponse findItem(Long itemId) {
        ItemResponse cached = itemCacheReader.findItem(itemId);
        int stockQuantity = itemRepository.findStockQuantityById(itemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ITEM_NOT_FOUND));
        return cached.withStockQuantity(stockQuantity);
    }

    //새상품이 생기기 때문에 목록 캐시를 비운다. -> 영향받는 키를 일일이 찾기 어려워서
    @Transactional
    @CacheEvict(value = CacheNames.ITEMS, allEntries = true)
    public ItemCreateResponse createItem(ItemCreateRequest request) {
        Item item = itemRepository.save(request.toEntity());
        return new ItemCreateResponse(item.getId());
    }

    //어떤 상품이 어느 페이지에 어떻게 캐시될지 모르니 일단 비운다.
    @Transactional
    @Caching(evict = {
            @CacheEvict(value = CacheNames.ITEM, key = "#itemId"),
            @CacheEvict(value = CacheNames.ITEMS, allEntries = true)
    })
    public void updateItem(Long itemId, ItemUpdateRequest request) {
        Item item = itemRepository.findById(itemId).orElseThrow(() -> new BusinessException(ErrorCode.ITEM_NOT_FOUND));

        item.update(request.name(), request.price(), request.stockQuantity());
        switch (item) {
            case Book b -> b.updateBookInfo(request.author(), request.isbn());
            case Album a -> a.updateAlbumInfo(request.artist(), request.etc());
            case Movie m -> m.updateMovieInfo(request.director(), request.actor());
            default -> throw new IllegalStateException("알 수 없는 상품 종류입니다.");
        }
    }
}