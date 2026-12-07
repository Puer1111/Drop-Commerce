package com.dc.dc.member.repository;

import com.dc.dc.member.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {

    boolean existsByLoginIdIgnoreCase(String loginId);
}
