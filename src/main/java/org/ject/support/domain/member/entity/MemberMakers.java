package org.ject.support.domain.member.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.ject.support.domain.base.BaseTimeEntity;
import org.ject.support.common.audit.Auditable;
import org.ject.support.domain.member.Availability;
import org.ject.support.domain.member.MakersTeam;
import org.ject.support.domain.member.CareerLevel;

@Entity
@Getter
@Builder
@Table(name = "member_makers")
@SQLDelete(sql = "UPDATE member_makers SET id = id WHERE id = ?")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class MemberMakers extends BaseTimeEntity implements Auditable {

    @Id
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id", nullable = false)
    private MemberActivity memberActivity;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private MakersTeam makersTeam;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private Availability mentoringAvailability;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private Availability projectSupplementAvailability;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private Availability speakerAvailability;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private CareerLevel careerLevel;

    @Column(length = 255)
    private String skills;

    @Column(length = 30)
    private String company;

    @Column(length = 30)
    private String expertTopics;

    @Column(length = 20)
    private String activityCertNumber;

    public static MemberMakers create(
        MemberActivity memberActivity,
        MakersTeam makersTeam,
        Availability mentoringAvailability,
        Availability projectSupplementAvailability,
        Availability speakerAvailability,
        CareerLevel careerLevel,
        String skills,
        String company,
        String expertTopics,
        String activityCertNumber
    ){
        return MemberMakers.builder()
            .memberActivity(memberActivity)
            .makersTeam(makersTeam)
            .mentoringAvailability(mentoringAvailability)
            .projectSupplementAvailability(projectSupplementAvailability)
            .speakerAvailability(speakerAvailability)
            .careerLevel(careerLevel)
            .skills(skills)
            .company(company)
            .expertTopics(expertTopics)
            .activityCertNumber(activityCertNumber)
            .build();
    }

    // 전달된 메이커스팀 상세정보 수정
    public void update(MakersTeam makersTeam, Availability mentoringAvailability,
        Availability projectSupplementAvailability, Availability speakerAvailability, CareerLevel careerLevel,
        String skills, String company, String expertTopics, String activityCertNumber) {
        if (makersTeam != null) this.makersTeam = makersTeam;
        if (mentoringAvailability != null) this.mentoringAvailability = mentoringAvailability;
        if (projectSupplementAvailability != null) this.projectSupplementAvailability = projectSupplementAvailability;
        if (speakerAvailability != null) this.speakerAvailability = speakerAvailability;
        if (careerLevel != null) this.careerLevel = careerLevel;
        if (skills != null) this.skills = skills;
        if (company != null) this.company = company;
        if (expertTopics != null) this.expertTopics = expertTopics;
        if (activityCertNumber != null) this.activityCertNumber = activityCertNumber;
    }

    // 메이커스팀 정보 변경이력을 상위 구성원 ID로 연결
    @Override
    public String resolveAuditTargetId(String entityId, String contextTargetId) {
        return memberActivity == null
            ? Auditable.super.resolveAuditTargetId(entityId, contextTargetId)
            : String.valueOf(memberActivity.getMemberId());
    }
}
