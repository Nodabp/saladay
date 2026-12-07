package com.saladay.kiosk.member;

/** Body of {@code POST /api/members/identify}; the format is checked by the service (INVALID_PHONE). */
public record IdentifyMemberRequest(String phoneNumber) {
}
