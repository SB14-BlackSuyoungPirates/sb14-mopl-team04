package com.sprint.mopl.content.adapter.persistence;

import com.sprint.mopl.content.domain.Content;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ContentRepository extends JpaRepository<Content, UUID>, ContentQuerydslRepository {

    Optional<Content> findByIdAndDeletedAtIsNull(UUID contentId);

    boolean existsByIdAndDeletedAtIsNull(UUID contentId);

    List<Content> findAllByIdInAndDeletedAtIsNull(Collection<UUID> contentIds);
}
