package io.github.gumitrio.backend.common.init;

import io.github.gumitrio.backend.item.domain.Album;
import io.github.gumitrio.backend.item.domain.Book;
import io.github.gumitrio.backend.item.domain.Item;
import io.github.gumitrio.backend.item.domain.Movie;
import io.github.gumitrio.backend.item.repository.ItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("local")
@RequiredArgsConstructor
public class InitDb implements ApplicationRunner {

    private final ItemRepository itemRepository;

    @Override
    public void run(ApplicationArguments args) {
        if (itemRepository.count() > 0) {
            return;
        }

        List<Item> items = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            items.add(new Book("책 " + i, 10000 + i * 1000, 100_000, "저자 " + i, "isbn-" + i));
            items.add(new Album("음반 " + i, 15000, 100_000, "가수 " + i, null));
            items.add(new Movie("영화 " + i, 20000, 100_000, "감독 " + i, "배우 " + i));
        }
        itemRepository.saveAll(items);
    }
}
