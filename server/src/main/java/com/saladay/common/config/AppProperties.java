package com.saladay.common.config;

import java.time.Duration;
import java.time.ZoneId;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Application specific settings ({@code app.*}).
 *
 * @param storage local disk storage for uploaded images
 * @param cors    CORS settings for the kiosk front-end
 * @param order   order rules (business day, unpaid order expiry, points)
 * @param toss    Toss Payments confirm API client
 * @param admin   back office settings
 */
@ConfigurationProperties("app")
public record AppProperties(@DefaultValue Storage storage,
                            @DefaultValue Cors cors,
                            @DefaultValue Order order,
                            @DefaultValue Toss toss,
                            @DefaultValue Admin admin) {

    /**
     * @param root            directory on disk; DB image columns are paths relative to it
     * @param publicUrlPrefix URL prefix under which files in {@code root} are served
     */
    public record Storage(@DefaultValue("./uploads") String root,
                          @DefaultValue("/files/") String publicUrlPrefix) {

        /** Turns a stored relative path (e.g. {@code menus/a.jpg}) into a URL path, or null. */
        public String toPublicUrl(String relativePath) {
            if (relativePath == null || relativePath.isBlank()) {
                return null;
            }
            String prefix = publicUrlPrefix.endsWith("/") ? publicUrlPrefix : publicUrlPrefix + "/";
            String path = relativePath.startsWith("/") ? relativePath.substring(1) : relativePath;
            return prefix + path;
        }
    }

    public record Cors(@DefaultValue({"http://localhost:5173", "http://127.0.0.1:5173"})
                       List<String> allowedOrigins) {
    }

    /**
     * @param zone              store time zone; defines the business day for pickup numbers
     * @param unpaidExpiry      CREATED orders older than this are cancelled by the expiry job
     * @param expiryJobEnabled  whether the scheduled expiry job runs
     * @param expiryJobInterval delay between expiry job runs
     * @param pointEarnPercent  points earned on PAID, as a percentage of the paid (payable) amount
     * @param pointValidity     validity of earned points (stored as {@code expires_at})
     */
    public record Order(@DefaultValue("Asia/Seoul") ZoneId zone,
                        @DefaultValue("30m") Duration unpaidExpiry,
                        @DefaultValue("true") boolean expiryJobEnabled,
                        @DefaultValue("1m") Duration expiryJobInterval,
                        @DefaultValue("5") int pointEarnPercent,
                        @DefaultValue("1825d") Duration pointValidity) {
    }

    /**
     * First admin account, created at start-up only while {@code admin_accounts} is empty.
     *
     * @param initialUsername login name ({@code ADMIN_USERNAME})
     * @param initialPassword plain password ({@code ADMIN_PASSWORD}); blank = no account is created
     * @param maxImageBytes   largest accepted menu image upload
     */
    public record Admin(@DefaultValue("admin") String initialUsername,
                        String initialPassword,
                        @DefaultValue("5242880") long maxImageBytes) {

        @Override
        public String toString() {
            return "Admin[initialUsername=" + initialUsername + ", initialPassword="
                    + (initialPassword == null || initialPassword.isBlank() ? "<unset>" : "***")
                    + ", maxImageBytes=" + maxImageBytes + "]";
        }
    }

    /**
     * @param secretKey      Toss secret key ({@code TOSS_SECRET_KEY}); blank = payments not configured
     * @param baseUrl        Toss API base URL (overridden in tests)
     * @param connectTimeout TCP connect timeout
     * @param readTimeout    response timeout of the confirm call
     */
    public record Toss(String secretKey,
                       @DefaultValue("https://api.tosspayments.com") String baseUrl,
                       @DefaultValue("3s") Duration connectTimeout,
                       @DefaultValue("15s") Duration readTimeout) {

        public boolean configured() {
            return secretKey != null && !secretKey.isBlank();
        }

        /** Never print the secret. */
        @Override
        public String toString() {
            return "Toss[secretKey=" + (configured() ? "***" : "<unset>") + ", baseUrl=" + baseUrl
                    + ", connectTimeout=" + connectTimeout + ", readTimeout=" + readTimeout + "]";
        }
    }
}
