package worldsim.desktop;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ChangeDebouncerTest {

    @Test
    void nothingChangedMeansNoRestart() {
        ChangeDebouncer debouncer = new ChangeDebouncer(500, 7);
        assertThat(debouncer.shouldRestart(7, 0)).isFalse();
        assertThat(debouncer.shouldRestart(7, 10_000)).isFalse();
    }

    @Test
    void aChangeRestartsOnlyAfterTheFilesHaveBeenQuietForTheWholePeriod() {
        ChangeDebouncer debouncer = new ChangeDebouncer(500, 1);
        assertThat(debouncer.shouldRestart(2, 1000)).isFalse();
        assertThat(debouncer.shouldRestart(2, 1400)).isFalse();
        assertThat(debouncer.shouldRestart(2, 1500)).isTrue();
        assertThat(debouncer.shouldRestart(2, 1600)).isFalse();
    }

    @Test
    void aBurstOfChangesCausesOneRestartAfterTheLastOne() {
        ChangeDebouncer debouncer = new ChangeDebouncer(500, 1);
        assertThat(debouncer.shouldRestart(2, 1000)).isFalse();
        assertThat(debouncer.shouldRestart(3, 1300)).isFalse();
        assertThat(debouncer.shouldRestart(4, 1600)).isFalse();
        assertThat(debouncer.shouldRestart(4, 2000)).isFalse();
        assertThat(debouncer.shouldRestart(4, 2100)).isTrue();
        assertThat(debouncer.shouldRestart(4, 2200)).isFalse();
    }

    @Test
    void aLaterChangeRestartsAgain() {
        ChangeDebouncer debouncer = new ChangeDebouncer(100, 1);
        debouncer.shouldRestart(2, 0);
        assertThat(debouncer.shouldRestart(2, 100)).isTrue();
        debouncer.shouldRestart(3, 5000);
        assertThat(debouncer.shouldRestart(3, 5100)).isTrue();
    }
}
