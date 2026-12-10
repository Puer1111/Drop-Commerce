package com.dc.dc.auth.entity;

import com.dc.dc.member.entity.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "member_credentials",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_member_credentials_member_id", columnNames = "member_id"),
                @UniqueConstraint(name = "uk_member_credentials_login_id", columnNames = "login_id")
        }
)
public class LocalCredential {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "login_id", nullable = false, length = 20)
    private String loginId;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    protected LocalCredential() {
    }

    public LocalCredential(Member member, String loginId, String passwordHash) {
        this.member = member;
        this.loginId = loginId;
        this.passwordHash = passwordHash;
    }

    public Member getMember() {
        return member;
    }

    public String getLoginId() {
        return loginId;
    }

    public String getPasswordHash() {
        return passwordHash;
    }
}
