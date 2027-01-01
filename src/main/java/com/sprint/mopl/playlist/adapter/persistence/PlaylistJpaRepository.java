package com.sprint.mopl.playlist.adapter.persistence;

import com.sprint.mopl.playlist.domain.Playlist;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Playlist p where p.id = :id")
    Optional<Playlist> findByIdForUpdate(@Param("id") UUID id);
}
