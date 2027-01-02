package com.sprint.mopl.playlist.application.required;

import com.sprint.mopl.content.domain.Content;
import java.util.UUID;

public interface PlaylistContentRefReader {

    Content getReferenceById(UUID contentId);
}
