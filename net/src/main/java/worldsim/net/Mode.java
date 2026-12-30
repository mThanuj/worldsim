package worldsim.net;

/** How a server runs its clock. */
public enum Mode {
    /** One local player: pause and the speeds work, as in the single-player game. */
    SOLO,
    /** Several players: one fixed speed, no pause. */
    MULTIPLAYER
}
