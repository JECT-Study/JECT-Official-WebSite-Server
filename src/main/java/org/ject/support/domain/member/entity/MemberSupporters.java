package org.ject.support.domain.member.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

@Entity
@Getter
@Builder(access = AccessLevel.PRIVATE)
@Table(name = "member_supporters")
@SQLDelete(sql = "UPDATE member_supporters SET id = id WHERE id = ?")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class MemberSupporters extends BaseTimeEntity implements Auditable {

    @Id
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id", nullable = false)
    private MemberActivity memberActivity;

    @Column(length = 20)
    private String activityCertNumber;

    // 운영 서포터즈 관리 항목 생성
    public static MemberSupporters create(MemberActivity memberActivity, String activityCertNumber) {
        return MemberSupporters.builder()
            .memberActivity(memberActivity)
            .activityCertNumber(activityCertNumber)
            .build();
    }

    // 전달된 운영 서포터즈 구성원 상세정보 수정
    public void update(String activityCertNumber) {
        if (activityCertNumber != null) this.activityCertNumber = activityCertNumber;
    }

    // 서포터즈 정보 변경이력을 상위 구성원 ID로 연결
    @Override
    public String resolveAuditTargetId(String entityId, String contextTargetId) {
        return memberActivity == null
            ? Auditable.super.resolveAuditTargetId(entityId, contextTargetId)
            : String.valueOf(memberActivity.getMemberId());
    }
}
