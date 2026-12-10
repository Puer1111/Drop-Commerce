package com.dc.dc.member.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "members",
        uniqueConstraints = @UniqueConstraint(name = "uk_members_email", columnNames = "email")
)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "display_name", nullable = false, length = 50)
    private String displayName;

    @Column(nullable = true, length = 254)
    private String email;

    @Column(name = "postcode", length = 10)
    private String postcode;

    @Column(name = "road_address", length = 300)
    private String roadAddress;

    @Column(name = "detail_address", length = 300)
    private String detailAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MemberRole role;

    protected Member() {
    }

    public Member(
            String displayName,
            String email,
            MemberRole role,
            String postcode,
            String roadAddress,
            String detailAddress
    ) {
        this.displayName = displayName;
        this.email = email;
        this.role = role;
        updateAddress(postcode, roadAddress, detailAddress);
    }

    public Long getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getEmail() {
        return email;
    }

    public String getPostcode() {
        return postcode;
    }

    public String getRoadAddress() {
        return roadAddress;
    }

    public String getDetailAddress() {
        return detailAddress;
    }

    public MemberRole getRole() {
        return role;
    }

    public void updateAddress(String postcode, String roadAddress, String detailAddress) {
        this.postcode = postcode;
        this.roadAddress = roadAddress;
        this.detailAddress = detailAddress;
    }

    public void updateDisplayName(String displayName) {
        this.displayName = displayName;
    }
}
