package worldsim.sim;

/**
 * One entry of the command log.
 *
 * @param day     the tick (day number) at whose start the command was applied
 * @param command the command
 */
public record AppliedCommand(long day, Command command) {}
