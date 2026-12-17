package org.hit.renalinsight.service.ai;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class AiPredictionTest {
    @Test void acceptsModelLabels() {
        assertEquals("CKD_RISK", new AiPrediction("CKD_RISK").outcome());
        assertEquals("NORMAL", new AiPrediction("NORMAL").outcome());
    }

    @Test void rejectsUnsupportedLabel() {
        assertThrows(IllegalArgumentException.class, () -> new AiPrediction("STAGE_3"));
    }

    @Test void rejectsMissingLabel() {
        assertThrows(IllegalArgumentException.class, () -> new AiPrediction(null));
    }
}
