package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LocalAddressesTest {

    @Test
    void everyAddressIsAnIpv4AddressAndNoneIsALoopbackOrLinkLocalOne() {
        // The list may be empty (no network); whatever is there must be usable by another computer.
        for (String address : LocalAddresses.ipv4()) {
            assertThat(address).matches("\\d{1,3}(\\.\\d{1,3}){3}");
            assertThat(address).doesNotStartWith("127.").doesNotStartWith("169.254.");
        }
    }
}
