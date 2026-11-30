package airportchaos;

import airportchaos.util.AirportException;
import airportchaos.util.TimeUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.fail;

class TimeUtilTest {
    @Test
    void malformedTimestampsAreRejected() {
        String[] bad = {
                "2026-02-30 10:00",
                "2026-02-29 10:00",
                "2026-13-01 10:00",
                "2026-11-27 25:00",
                "2026-11-27 09:60",
                "2026/11/27 09:00",
                "2026-11-27T09:00",
                "2026-11-27 9:00",
                "2026-1a-27 09:00",
                "",
                "garbage"
        };
        for (String text : bad) {
            try {
                TimeUtil.parse(text);
                fail("should reject '" + text + "'");
            } catch (AirportException expected) {
            }
        }
    }
}
