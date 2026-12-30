package worldsim.tools;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SimMainTest {

    @Test
    void reportHasOneCurveRowPerYearAndAFinalCampSection() {
        String report = SimMain.run(3, 2);
        assertThat(report).contains("Population curve: 8 founding camps, 2 years");
        assertThat(report).contains("Final camps");
        long rows = report.lines().filter(line -> line.matches("^\\s*[12]\\s+\\d+\\s+.*")).count();
        assertThat(rows).isEqualTo(2);
    }

    @Test
    void reportEndsWithAnInvariantVerdict() {
        assertThat(SimMain.run(3, 1)).contains("Invariants: ok");
    }

    @Test
    void sameSeedAndYearsGiveTheSameReport() {
        assertThat(SimMain.run(5, 2)).isEqualTo(SimMain.run(5, 2));
    }

    @Test
    void theReportNamesEveryFoundingCamp() {
        String report = SimMain.run(7, 1);
        assertThat(report.lines().filter(l -> l.startsWith("  ")).count()).isGreaterThanOrEqualTo(8);
    }
}
