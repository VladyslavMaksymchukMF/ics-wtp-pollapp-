package com.example.pollapp.web;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WebModelAdviceTest {

    @Test
    void appZone_returnsConfiguredZone() {
        assertThat(new WebModelAdvice().appZone()).isEqualTo("UTC");
    }
}
