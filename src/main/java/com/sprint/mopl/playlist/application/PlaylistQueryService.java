package com.sprint.mopl.playlist.application;

import com.sprint.mopl.global.dto.CursorResponse;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.playlist.adapter.persistence.PlaylistJpaRepository;
import com.sprint.mopl.playlist.adapter.web.dto.request.PlaylistListRequest;
import com.sprint.mopl.playlist.adapter.web.dto.response.PlaylistDto;
import com.sprint.mopl.playlist.application.provided.query.PlaylistQueryUseCase;
import com.sprint.mopl.playlist.domain.Playlist;
import com.sprint.mopl.playlist.domain.exception.PlaylistErrorType;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlaylistQueryService implements PlaylistQueryUseCase {

    private final PlaylistJpaRepository playlistJpaRepository;
    private final PlaylistDtoAssembler playlistDtoAssembler;

    @Override
    public PlaylistDto getPlaylist(UUID currentUserId, UUID playlistId) {
        Playlist playlist =
                playlistJpaRepository
                        .findWithOwnerById(playlistId)
                        .orElseThrow(() ->
                                new MoplException(
                                        PlaylistErrorType.PLAYLIST_NOT_FOUND,
                                        Map.of("playlistId", String.valueOf(playlistId))));
        return playlistDtoAssembler.toDto(playlist, currentUserId);
    }

    @Override
    public CursorResponse<PlaylistDto> getPlaylists(
            UUID currentUserId, PlaylistListRequest request) {
        validateSortBy(request.sortBy());

        Instant cursorUpdatedAt = null;
        Long cursorSubscriberCount = null;
        if (request.cursor() == null) {
            if (request.idAfter() != null) {
                throw new MoplException(
                        CommonErrorType.INVALID_CURSOR,
                        Map.of("idAfter", "cursor 없이 idAfter만 사용할 수 없습니다"));
            }
        } else {
            if (request.idAfter() == null) {
                throw new MoplException(
                        CommonErrorType.INVALID_CURSOR,
                        Map.of("idAfter", "cursor와 idAfter는 함께 전달해야 합니다"));
            }
            if (PlaylistListRequest.SORT_BY_SUBSCRIBE_COUNT.equals(request.sortBy())) {
                cursorSubscriberCount = parseLongCursor(request.cursor());
            } else {
                cursorUpdatedAt = parseInstantCursor(request.cursor());
            }
        }

        List<Playlist> fetched =
                playlistJpaRepository.findPageByFilter(
                        request.keywordLike(),
                        request.ownerIdEqual(),
                        request.subscriberIdEqual(),
                        request.sortBy(),
                        cursorUpdatedAt,
                        cursorSubscriberCount,
                        request.idAfter(),
                        request.limit(),
                        request.sortDirection());
        long totalCount =
                playlistJpaRepository.countByFilter(
                        request.keywordLike(), request.ownerIdEqual(), request.subscriberIdEqual());

        boolean hasNext = fetched.size() > request.limit();
        List<Playlist> page = hasNext ? fetched.subList(0, request.limit()) : fetched;

        String nextCursor = null;
        UUID nextIdAfter = null;
        if (hasNext && !page.isEmpty()) {
            Playlist last = page.getLast();
            nextCursor =
                    PlaylistListRequest.SORT_BY_SUBSCRIBE_COUNT.equals(request.sortBy())
                            ? String.valueOf(last.getSubscriberCount())
                            : last.getUpdatedAt().toString();
            nextIdAfter = last.getId();
        }

        List<PlaylistDto> data = playlistDtoAssembler.toDtos(page, currentUserId);
        return new CursorResponse<>(
                data,
                nextCursor,
                nextIdAfter,
                hasNext,
                totalCount,
                request.sortBy(),
                request.sortDirection());
    }

    private void validateSortBy(String sortBy) {
        if (!PlaylistListRequest.SORT_BY_UPDATED_AT.equals(sortBy)
                && !PlaylistListRequest.SORT_BY_SUBSCRIBE_COUNT.equals(sortBy)) {
            throw new MoplException(
                    CommonErrorType.INVALID_REQUEST,
                    Map.of("sortBy", "지원하지 않는 정렬 기준입니다: " + sortBy));
        }
    }

    private Instant parseInstantCursor(String cursor) {
        try {
            return Instant.parse(cursor);
        } catch (DateTimeParseException e) {
            throw new MoplException(
                    CommonErrorType.INVALID_CURSOR, Map.of("cursor", "유효하지 않은 날짜 커서 형식입니다"), e);
        }
    }

    private Long parseLongCursor(String cursor) {
        try {
            return Long.parseLong(cursor);
        } catch (NumberFormatException e) {
            throw new MoplException(
                    CommonErrorType.INVALID_CURSOR, Map.of("cursor", "유효하지 않은 숫자 커서 형식입니다"), e);
        }
    }
}
