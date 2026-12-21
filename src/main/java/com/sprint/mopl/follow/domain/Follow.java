package com.sprint.mopl.follow.domain;

import com.sprint.mopl.global.entity.BaseEntity;
import com.sprint.mopl.user.domain.User;
import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "follows",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_follows",
                        columnNames = {"follower_id", "followee_id"}),
        check =
                @CheckConstraint(
                        name = "ck_follows_not_self",
                        constraint = "follower_id <> followee_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Follow extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "follower_id", nullable = false, updatable = false)
    private User follower;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "followee_id", nullable = false, updatable = false)
    private User followee;
}
