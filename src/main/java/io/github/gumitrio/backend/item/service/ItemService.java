package io.github.gumitrio.backend.item.service;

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
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ItemService {
    private final ItemRepository itemRepository;

    public PageResponse<ItemSummaryResponse> findItems(Pageable pageable) {
        return PageResponse.from(
                itemRepository.findAll(pageable).map(ItemSummaryResponse::from)
        );
    }

    public ItemResponse findItem(Long itemId) {
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ITEM_NOT_FOUND));
        return ItemResponse.from(item);
    }

    @Transactional
    public ItemCreateResponse createItem(ItemCreateRequest request) {
        Item item = itemRepository.save(request.toEntity());
        return new ItemCreateResponse(item.getId());
    }

    @Transactional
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