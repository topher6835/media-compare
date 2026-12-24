package io.github.topher6835.mediacompare.filesystem;

/** Build-time policy for protected Windows exFAT Source access. No runtime override. */
public final class WindowsExfatSupport {
    public static final WindowsExfatSupport PRODUCTION = new WindowsExfatSupport(true);
    private final boolean available;

    // Package-local injection for native-boundary tests; production constructors use PRODUCTION.
    WindowsExfatSupport(boolean available) { this.available = available; }

    public boolean available() { return available; }

    public void requireAvailable() throws WindowsFileAccessException {
        if (!available) throw new WindowsFileAccessException(
                WindowsFileAccessException.Reason.UNSUPPORTED, "Production exFAT access is disabled");
    }
}
