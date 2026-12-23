package gr.tuc.tuclines.policy;

/** Απόφαση πολιτικής καιρού για μία αναχώρηση. */
public record WeatherDecision(Type type, int delayMinutes, String reason) {
    public enum Type { PROCEED, DELAY, CANCEL }
    public static WeatherDecision proceed() { return new WeatherDecision(Type.PROCEED, 0, null); }
    public static WeatherDecision delay(int totalDelayMinutes, String reason) { return new WeatherDecision(Type.DELAY, totalDelayMinutes, reason); }
    public static WeatherDecision cancel(String reason) { return new WeatherDecision(Type.CANCEL, 0, reason); }
}
