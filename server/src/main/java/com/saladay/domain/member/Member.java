package com.saladay.domain.member;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.saladay.domain.common.BaseTimeEntity;

/** Kiosk loyalty member, identified by phone number (digits only). */
@Entity
@Table(name = "members")
public class Member extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "phone_number", nullable = false, length = 20)
    private String phoneNumber;

    @Column(length = 50)
    private String name;

    @Enumerated(EnumType.STRING)
    // Explicit definition: Hibernate would otherwise expect char(1) for a length-1 enum column.
    @Column(columnDefinition = "varchar(1)")
    private Gender gender;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    protected Member() {
    }

    public Member(String phoneNumber) {
        this.phoneNumber = normalizePhoneNumber(phoneNumber);
    }

    /** Strips everything but digits, e.g. {@code 010-1234-5678 -> 01012345678}. */
    public static String normalizePhoneNumber(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("phone number is required");
        }
        String digits = raw.replaceAll("\\D", "");
        if (digits.length() < 9 || digits.length() > 15) {
            throw new IllegalArgumentException("invalid phone number");
        }
        return digits;
    }

    public Long getId() { return id; }
    public String getPhoneNumber() { return phoneNumber; }
    public String getName() { return name; }
    public Gender getGender() { return gender; }
    public LocalDate getBirthDate() { return birthDate; }
}
