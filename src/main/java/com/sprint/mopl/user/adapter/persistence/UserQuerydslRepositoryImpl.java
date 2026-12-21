package com.sprint.mopl.user.adapter.persistence;

import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class UserQuerydslRepositoryImpl implements UserQuerydslRepository {
    private final JPAQueryFactory jpaQueryFactory;
}
