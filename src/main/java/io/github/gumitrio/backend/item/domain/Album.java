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
@DiscriminatorValue("ALBUM")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Album extends Item {
    @Column(length = 100)
    private String artist;

    private String etc;

    public Album(String name, int price, int stockQuantity, String artist, String etc) {
        super(name, price, stockQuantity);
        this.artist = artist;
        this.etc = etc;
    }

    public void updateAlbumInfo(String artist, String etc) {
        if (artist != null && !artist.isBlank()) this.artist = artist;
        if (etc != null && !etc.isBlank()) this.etc = etc;
    }
}
