package com.itheima.consultant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ConsultantApplicationTests {

    @Test
    void applicationEntryPointExists() {
        assertThat(ConsultantApplication.class).isNotNull();
    }
}
