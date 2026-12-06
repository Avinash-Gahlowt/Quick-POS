package com.pos.m1;

import com.pos.tenancy.GstinValidator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GstinValidatorTest {

    @Test
    void shouldAcceptValidGstinWithMatchingState() {
        assertThat(GstinValidator.isValid("27AAPFU0939F1ZV", "27")).isTrue();
    }

    @Test
    void shouldRejectWrongLengthChecksumAndState() {
        assertThat(GstinValidator.isValid("27ABCDE1234F1Z5", "27")).isFalse();
        assertThat(GstinValidator.isValid("29ABCDE1234F1Z5", "27")).isFalse();
    }
}
