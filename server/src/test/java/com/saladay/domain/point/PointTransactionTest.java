package com.saladay.domain.point;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class PointTransactionTest {

    @Test
    void signMustMatchType() {
        assertThatCode(() -> PointTransaction.validateSign(PointTransactionType.EARN, 100)).doesNotThrowAnyException();
        assertThatCode(() -> PointTransaction.validateSign(PointTransactionType.USE, -100)).doesNotThrowAnyException();
        assertThatCode(() -> PointTransaction.validateSign(PointTransactionType.ADJUST, -1)).doesNotThrowAnyException();
        assertThatIllegalArgumentException().isThrownBy(() -> PointTransaction.validateSign(PointTransactionType.EARN, -1));
        assertThatIllegalArgumentException().isThrownBy(() -> PointTransaction.validateSign(PointTransactionType.USE, 100));
        assertThatIllegalArgumentException().isThrownBy(() -> PointTransaction.validateSign(PointTransactionType.ADJUST, 0));
    }
}
