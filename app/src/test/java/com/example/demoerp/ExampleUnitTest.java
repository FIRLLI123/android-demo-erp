package com.example.demoerp;

import com.example.demoerp.widget.SpringValue;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Unit test verifikasi fisika pegas pill GlassTabBar sesuai kriteria PRD:
 * Lebar pill maksimum dari posisi diam pada 60 fps sekitar:
 * - 233 (lompat 3 tab)
 * - 184 (lompat 2 tab)
 * - 135 (lompat 1 tab)
 * dengan toleransi ±4.
 */
public class ExampleUnitTest {

    private float simulateMaxPillWidth(int tabJump) {
        SpringValue backSpring = new SpringValue(0f, 11f, 0.72f);
        SpringValue frontSpring = new SpringValue(0f, 19f, 0.55f);
        backSpring.setTarget(tabJump);
        frontSpring.setTarget(tabJump);

        float dt = 1f / 60f;
        float maxW = 86f;

        for (int frame = 0; frame < 180; frame++) {
            boolean d1 = backSpring.step(dt);
            boolean d2 = frontSpring.step(dt);

            float pL = Math.min(backSpring.getValue(), frontSpring.getValue());
            float pR = Math.max(backSpring.getValue(), frontSpring.getValue());

            float xL = 81f + pL * (308f / 3f);
            float xR = 81f + pR * (308f / 3f);

            float left = Math.max(38f, xL - 43f);
            float right = Math.min(432f, xR + 43f);
            float w = right - left;
            if (w > maxW) {
                maxW = w;
            }
            if (d1 && d2) break;
        }
        return maxW;
    }

    @Test
    public void pillSpringMaxWidths_matchPrdTolerance() {
        float max1 = simulateMaxPillWidth(1);
        float max2 = simulateMaxPillWidth(2);
        float max3 = simulateMaxPillWidth(3);

        assertEquals("Lompat 1 tab harus sekitar 135 (±4)", 135f, max1, 4f);
        assertEquals("Lompat 2 tab harus sekitar 184 (±4)", 184f, max2, 4f);
        assertEquals("Lompat 3 tab harus sekitar 233 (±4)", 233f, max3, 4f);
    }
}
