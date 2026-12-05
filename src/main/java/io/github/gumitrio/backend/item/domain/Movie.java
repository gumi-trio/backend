package io.github.gumitrio.backend.item.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@DynamicUpdate
@DiscriminatorValue("MOVIE")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Movie extends Item {
    @Column(length = 100)
    private String director;

    @Column(length = 100)
    private String actor;

    public Movie(String name, int price, int stockQuantity, String director, String actor) {
        super(name, price, stockQuantity);
        this.director = director;
        this.actor = actor;
    }

    public void updateMovieInfo(String director, String actor) {
        if (director != null && !director.isBlank()) this.director = director;
        if (actor != null && !actor.isBlank()) this.actor = actor;
    }
}
