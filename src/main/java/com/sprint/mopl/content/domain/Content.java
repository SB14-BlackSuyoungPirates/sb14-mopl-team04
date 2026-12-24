package com.sprint.mopl.content.domain;

import com.sprint.mopl.global.entity.BaseSoftDeleteEntity;
import com.sprint.mopl.global.type.ContentType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.HashSet;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "contents",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_contents_external",
                        columnNames = {"external_source", "external_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Content extends BaseSoftDeleteEntity {
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ContentType type;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(nullable = false, length = 500)
    private String thumbnailUrl;

    @Column(nullable = false)
    private int reviewCount;

    @Column(nullable = false)
    private long watcherCount;

    @Column(nullable = false)
    private double averageRating;

    @Column(length = 100)
    private String externalId;

    @Column(nullable = false, length = 20)
    private String externalSource;

    @ElementCollection
    @CollectionTable(name = "tags", joinColumns = @JoinColumn(name = "content_id"))
    @Column(name = "name", nullable = false, length = 50)
    private Set<String> tags = new HashSet<>();

    private Content(
            ContentType type,
            String title,
            String description,
            String thumbnailUrl,
            Set<String> tags,
            String externalSource,
            String externalId) {
        this.type = type;
        this.title = title;
        this.description = description;
        this.thumbnailUrl = thumbnailUrl;
        if (tags != null) {
            this.tags.addAll(tags);
        }
        this.externalSource = externalSource;
        this.externalId = externalId;
    }

    public static Content create(
            ContentType type,
            String title,
            String description,
            String thumbnailUrl,
            Set<String> tags,
            String externalSource,
            String externalId) {
        return new Content(
                type, title, description, thumbnailUrl, tags, externalSource, externalId);
    }

    public static Content createManual(
            ContentType type,
            String title,
            String description,
            String thumbnailUrl,
            Set<String> tags) {
        return new Content(
                type, title, description, thumbnailUrl, tags, ContentSource.MANUAL.name(), null);
    }
}
