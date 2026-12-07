package com.saladay.kiosk.member;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    /** Finds or creates the member for a phone number (01012345678). */
    @PostMapping("/identify")
    public MemberResponse identify(@RequestBody IdentifyMemberRequest request) {
        return memberService.identify(request.phoneNumber());
    }
}
