package com.sprint.mopl.playlist.adapter.persistence;

import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.playlist.application.required.PlaylistContentRefReader;
import jakarta.persistence.EntityManager;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class PlaylistContentRefPersistenceAdapter implements PlaylistContentRefReader {

    private final EntityManager entityManager;

    @Override
    public Content getReferenceById(UUID contentId) {
        return entityManager.getReference(Content.class, contentId);
    }
}
