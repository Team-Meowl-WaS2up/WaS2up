package com.meowl.was2up.appointment.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

/** 참여자가 고른 음식 키워드. 추천 때 같은 키워드를 고른 사람 수가 가중치가 된다. */
@Entity
@Table(
    name = "participant_keywords",
    uniqueConstraints = [UniqueConstraint(columnNames = ["participant_id", "keyword"])],
)
class ParticipantKeyword(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "participant_id", nullable = false)
    var participant: Participant,
    @Column(nullable = false, length = 50)
    var keyword: String,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
}
