package going9.laptopgg.insight;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Set;

@Component
public class InsightRecorder {
    private static final Logger log = LoggerFactory.getLogger(InsightRecorder.class);
    private static final Set<String> ALLOWED_SLOTS = Set.of("A", "B", "detail", "compare", "question", "check", "catalog");
    private static final int MAX_UPSERT_ATTEMPTS = 10;

    private final JdbcClient jdbc;
    private final Clock clock;

    @Autowired
    public InsightRecorder(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public InsightRecorder(JdbcClient jdbc) {
        this(jdbc, Clock.systemUTC());
    }

    public void record(InsightEvent event, String slot, Long laptopId, Conditions conditions) {
        if (event == null) {
            return;
        }
        try {
            Conditions effective = conditions == null ? Conditions.none() : conditions;
            LocalDate eventDate = InsightTime.today(clock);
            String safeSlot = slot == null ? "" : slot.trim();
            if (!safeSlot.isEmpty() && !ALLOWED_SLOTS.contains(safeSlot)) {
                safeSlot = "";
            }
            long safeLaptopId = laptopId == null || laptopId < 0 ? 0L : laptopId;
            upsert(eventDate, event.name(), safeSlot, safeLaptopId, effective.purposeKey(),
                    effective.budgetBand(), effective.carryKey(), effective.osKey());
        } catch (RuntimeException ex) {
            // Never break a user-facing request; log only the exception type, not raw request data.
            log.warn("Insight aggregate write failed: {}", ex.getClass().getSimpleName());
        }
    }

    private void upsert(LocalDate eventDate, String event, String slot, long laptopId, String purpose,
                        int budgetBand, String carry, String osKey) {
        for (int attempt = 0; attempt < MAX_UPSERT_ATTEMPTS; attempt++) {
            try {
                jdbc.sql("""
                        merge into insight_daily t
                        using (
                            select cast(:eventDate as date) as event_date,
                                   cast(:event as varchar) as event,
                                   cast(:slot as varchar) as slot,
                                   cast(:laptopId as bigint) as laptop_id,
                                   cast(:purpose as varchar) as purpose,
                                   cast(:budgetBand as integer) as budget_band,
                                   cast(:carry as varchar) as carry,
                                   cast(:osKey as varchar) as os_key
                        ) s
                        on t.event_date = s.event_date
                           and t.event = s.event
                           and t.slot = s.slot
                           and t.laptop_id = s.laptop_id
                           and t.purpose = s.purpose
                           and t.budget_band = s.budget_band
                           and t.carry = s.carry
                           and t.os_key = s.os_key
                        when matched then update set count = t.count + 1
                        when not matched then insert
                            (event_date, event, slot, laptop_id, purpose, budget_band, carry, os_key, count)
                        values
                            (s.event_date, s.event, s.slot, s.laptop_id, s.purpose, s.budget_band, s.carry, s.os_key, 1)
                        """)
                        .param("eventDate", eventDate)
                        .param("event", event)
                        .param("slot", slot)
                        .param("laptopId", laptopId)
                        .param("purpose", purpose)
                        .param("budgetBand", budgetBand)
                        .param("carry", carry)
                        .param("osKey", osKey)
                        .update();
                return;
            } catch (DataIntegrityViolationException | ConcurrencyFailureException ex) {
                if (attempt == MAX_UPSERT_ATTEMPTS - 1) {
                    throw ex;
                }
                Thread.yield();
            }
        }
    }

    public boolean laptopExists(long laptopId) {
        if (laptopId <= 0) {
            return false;
        }
        try {
            long found = jdbc.sql("select count(*) from laptop where id = :id")
                    .param("id", laptopId)
                    .query((rs, rowNum) -> rs.getLong(1))
                    .single();
            return found > 0;
        } catch (RuntimeException ex) {
            log.warn("Insight laptop check failed: {}", ex.getClass().getSimpleName());
            return false;
        }
    }
}
