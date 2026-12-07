package com.saladay.kiosk.member;

/** Identified member: masked phone and current point balance. */
public record MemberResponse(Long memberId, String maskedPhone, int availablePoints, boolean newMember) {
}
