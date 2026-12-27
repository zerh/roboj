package roboj.ios;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.time.zone.ZoneRulesProvider;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The time zones of {@code java.time}. MobiVM 3.0.2 comes without them, and {@code LocalDateTime.now()} fails with
 * "No time-zone data files registered". {@link TimeZone} does know them, so they are taken from there.
 */
final class IosZones extends ZoneRulesProvider {
    private static final long DAY = 86_400, STEP = 3 * DAY;
    /** From 1900 to 2100, in seconds. */
    private static final long FROM = -2_208_988_800L, TO = 4_102_444_800L;

    private final Map<String, ZoneRules> known = new ConcurrentHashMap<>();

    static void register() {
        try {
            ZoneRulesProvider.registerProvider(new IosZones());
        } catch (RuntimeException e) {
            // A later MobiVM that already has them.
        }
    }

    @Override
    protected Set<String> provideZoneIds() {
        return new HashSet<>(Arrays.asList(TimeZone.getAvailableIDs()));
    }

    @Override
    protected ZoneRules provideRules(String id, boolean forCaching) {
        return known.computeIfAbsent(id, i -> rules(TimeZone.getTimeZone(i)));
    }

    @Override
    protected NavigableMap<String, ZoneRules> provideVersions(String id) {
        return new TreeMap<>(Collections.singletonMap("phone", provideRules(id, false)));
    }

    private static int offset(TimeZone zone, long second) {
        return zone.getOffset(second * 1000) / 1000;
    }

    /** TimeZone only answers for a moment, so the changes are looked for: every few days, and then to the second. */
    static ZoneRules rules(TimeZone zone) {
        List<ZoneOffsetTransition> changes = new ArrayList<>();
        int before = offset(zone, FROM), first = before;
        for (long at = FROM; at < TO; at += STEP) {
            int after = offset(zone, at + STEP);
            if (after == before) continue;
            long low = at, high = at + STEP;
            while (high - low > 1) {
                long middle = low + (high - low) / 2;
                if (offset(zone, middle) == before) low = middle;
                else high = middle;
            }
            // Two changes close together: the second one is found from here.
            after = offset(zone, high);
            ZoneOffset old = ZoneOffset.ofTotalSeconds(before);
            changes.add(ZoneOffsetTransition.of(LocalDateTime.ofEpochSecond(high, 0, old), old, ZoneOffset.ofTotalSeconds(after)));
            before = after;
            at = high - STEP;
        }
        ZoneOffset standard = ZoneOffset.ofTotalSeconds(zone.getRawOffset() / 1000);
        return ZoneRules.of(standard, ZoneOffset.ofTotalSeconds(first), Collections.emptyList(), changes, Collections.emptyList());
    }
}
