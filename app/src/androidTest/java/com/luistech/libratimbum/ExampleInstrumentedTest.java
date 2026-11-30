package com.luistech.libratimbum;

import android.content.Context;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

// Teste que roda no aparelho
@RunWith(AndroidJUnit4.class)
public class ExampleInstrumentedTest {
    @Test
    public void useAppContext() {
        // Contexto do app
        Context appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals("com.luistech.libratimbum", appContext.getPackageName());
    }
}