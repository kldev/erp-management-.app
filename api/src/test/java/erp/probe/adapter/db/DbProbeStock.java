package erp.probe.adapter.db;

import erp.probe.application.ProbeStock;
import erp.probe.domain.StockLine;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class DbProbeStock implements ProbeStock {

    private final JdbcClient db;

    DbProbeStock(@Qualifier("writeJdbc") JdbcClient db) {
        this.db = db;
    }

    @Override
    public void issue(List<StockLine> lines) {
        db.sql("call app.probe_stock_issue(?, ?)")
                .param(lines.stream().map(StockLine::product).toArray(String[]::new))
                .param(lines.stream().map(StockLine::quantity).toArray(Integer[]::new))
                .update();
    }
}
