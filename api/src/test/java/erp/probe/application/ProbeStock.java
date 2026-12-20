package erp.probe.application;

import erp.probe.domain.StockLine;
import java.util.List;

/** Port. Needs an open write session. */
public interface ProbeStock {

    void issue(List<StockLine> lines);
}
