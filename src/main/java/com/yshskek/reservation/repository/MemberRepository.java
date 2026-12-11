package com.yshskek.reservation.repository;

import com.yshskek.reservation.domain.Member;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {

    boolean existsByPhone(String phone);
}
