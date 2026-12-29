package com.sprint.mopl.playlist.adapter.persistence;

import com.sprint.mopl.playlist.domain.Playlist;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlaylistJpaRepository
        extends JpaRepository<Playlist, UUID>, PlaylistQuerydslRepository {

    @Query(
            """
            select p
            from Playlist p
            join fetch p.owner
            where p.id = :id
            """)
    Optional<Playlist> findWithOwnerById(@Param("id") UUID id);
}
