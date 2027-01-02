package com.sprint.mopl.playlist.adapter.persistence;

import com.sprint.mopl.playlist.domain.PlaylistContent;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlaylistContentJpaRepository extends JpaRepository<PlaylistContent, UUID> {

    @Query(
            """
            select distinct pc
            from PlaylistContent pc
            join fetch pc.content c
            left join fetch c.tags
            where pc.playlist.id in :playlistIds
              and c.deletedAt is null
            order by pc.createdAt asc, pc.id asc
            """)
    List<PlaylistContent> findAllWithContentAndTagsByPlaylistIdIn(
            @Param("playlistIds") Collection<UUID> playlistIds);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from PlaylistContent pc where pc.playlist.id = :playlistId")
    int deleteAllByPlaylistId(@Param("playlistId") UUID playlistId);

    boolean existsByPlaylistIdAndContentId(UUID playlistId, UUID contentId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            "delete from PlaylistContent pc where pc.playlist.id = :playlistId and pc.content.id = :contentId")
    int deleteByPlaylistIdAndContentId(
            @Param("playlistId") UUID playlistId, @Param("contentId") UUID contentId);
}
