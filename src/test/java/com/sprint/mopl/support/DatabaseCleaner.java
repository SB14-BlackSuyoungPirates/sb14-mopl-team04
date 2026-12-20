package com.sprint.mopl.support;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// 통합 테스트에서 DB 데이터를 한 번에 비우는 청소 유틸
// 자동 롤백이 안 되는 테스트(비동기 등)가 끝난 뒤 clean()을 호출해 테스트 간 데이터 섞임을 방지함
@Component
public class DatabaseCleaner {

    @PersistenceContext private EntityManager entityManager;

    @Transactional
    public void clean() {
        entityManager.flush();
        entityManager.clear();

        @SuppressWarnings("unchecked")
        List<String> tableNames =
                entityManager
                        .createNativeQuery(
                                "SELECT tablename FROM pg_tables "
                                        + "WHERE schemaname = 'public' "
                                        + "AND tablename <> 'flyway_schema_history'")
                        .getResultList();

        if (tableNames.isEmpty()) {
            return;
        }

        String joinedTables =
                tableNames.stream()
                        .map(name -> "\"" + name + "\"")
                        .collect(Collectors.joining(", "));
        entityManager
                .createNativeQuery("TRUNCATE TABLE " + joinedTables + " RESTART IDENTITY CASCADE")
                .executeUpdate();
    }
}
