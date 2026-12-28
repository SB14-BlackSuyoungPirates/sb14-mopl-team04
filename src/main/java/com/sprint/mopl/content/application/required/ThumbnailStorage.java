package com.sprint.mopl.content.application.required;

import org.springframework.web.multipart.MultipartFile;

public interface ThumbnailStorage {

    // 파일을 저장하고 접근할 수 있는 전체 URL을 반환한다.
    String upload(MultipartFile file);

    // DB 저장이 실패했을 때 이미 올린 파일을 지우기 위해 필요
    void delete(String url);
}
