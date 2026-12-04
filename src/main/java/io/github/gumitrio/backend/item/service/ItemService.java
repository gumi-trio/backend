package io.github.gumitrio.backend.item.service;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.dto.PageResponse;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.item.domain.Item;
import io.github.gumitrio.backend.item.dto.ItemCreateRequest;
import io.github.gumitrio.backend.item.dto.ItemCreateResponse;
import io.github.gumitrio.backend.item.dto.ItemResponse;
import io.github.gumitrio.backend.item.dto.ItemSummaryResponse;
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
}