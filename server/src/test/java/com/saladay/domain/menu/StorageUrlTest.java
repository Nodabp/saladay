package com.saladay.domain.menu;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.saladay.common.config.AppProperties;
import com.saladay.domain.member.Member;

class StorageUrlTest {

    private final AppProperties.Storage storage = new AppProperties.Storage("./uploads", "/files");

    @Test
    void relativePathIsTurnedIntoPublicUrl() {
        assertThat(storage.toPublicUrl("menus/a.jpg")).isEqualTo("/files/menus/a.jpg");
        assertThat(storage.toPublicUrl("/menus/a.jpg")).isEqualTo("/files/menus/a.jpg");
        assertThat(storage.toPublicUrl(null)).isNull();
        assertThat(storage.toPublicUrl(" ")).isNull();
    }

    @Test
    void phoneNumbersAreNormalizedToDigits() {
        assertThat(Member.normalizePhoneNumber("010-1234-5678")).isEqualTo("01012345678");
    }
}
