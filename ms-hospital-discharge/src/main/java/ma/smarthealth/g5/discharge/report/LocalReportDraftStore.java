package ma.smarthealth.g5.discharge.report;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("local & !mysql & !prod & !production")
public class LocalReportDraftStore implements ReportDraftStore {
    private final ConcurrentHashMap<Long, Draft> drafts = new ConcurrentHashMap<>();
    public Optional<Draft> find(long id) { return Optional.ofNullable(drafts.get(id)); }
    public void put(long id, Draft draft) { drafts.put(id, draft); }
    public void restore(long id, Optional<Draft> previous) { if (previous.isPresent()) drafts.put(id, previous.get()); else drafts.remove(id); }
}
