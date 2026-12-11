package io.github.gumitrio.backend.item.service;


import io.github.gumitrio.backend.common.constants.CacheNames;
import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.dto.PageResponse;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.item.domain.Item;
import io.github.gumitrio.backend.item.dto.ItemResponse;
import io.github.gumitrio.backend.item.dto.ItemSummaryResponse;
import io.github.gumitrio.backend.item.repository.ItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/*
* 상품 정보 캐시 조회, ItemService 안에서 @Cacheable을 직접 호출하면 프록시를 거치지 않아
* 별도 빈으로 분리
*/
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ItemCacheReader {
    private final ItemRepository itemRepository;

    @Cacheable(CacheNames.ITEM)
    public ItemResponse findItem(Long itemId) {
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ITEM_NOT_FOUND));
        return ItemResponse.from(item);
    }

    @Cacheable(CacheNames.ITEMS)
    public PageResponse<ItemSummaryResponse> findItems(int page, int size){
        PageRequest pageRequest = PageRequest.of(page, size
        , Sort.by(Sort.Direction.ASC, "id"));

        return PageResponse.from(itemRepository.findAll(pageRequest).map(ItemSummaryResponse::from));
    }
}
