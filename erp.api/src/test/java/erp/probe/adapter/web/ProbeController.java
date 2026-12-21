package erp.probe.adapter.web;

import erp.probe.application.ChangeProbeDocument;
import erp.probe.application.ProbeDocuments;
import erp.probe.application.ProbeStock;
import erp.probe.domain.ProbeDocument;
import erp.probe.domain.ProbeStatus;
import erp.probe.domain.StockLine;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.PublicEndpoint;
import erp.shared.application.Chunk;
import erp.shared.application.WriteSession;
import erp.shared.domain.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/probe")
class ProbeController {

    record ApproveRequest(@NotNull @Positive Long version) {}

    record RenameRequest(
            @NotNull @Positive Long version, @NotBlank @Size(max = 20) String number) {}

    record IssueLine(@NotBlank String product, @NotNull @Positive Integer quantity) {}

    record IssueRequest(@NotEmpty List<@Valid IssueLine> lines) {}

    private final ChangeProbeDocument change;
    private final ProbeDocuments documents;
    private final ProbeStock stock;
    private final WriteSession writeSession;

    ProbeController(
            ChangeProbeDocument change,
            ProbeDocuments documents,
            ProbeStock stock,
            WriteSession writeSession) {
        this.change = change;
        this.documents = documents;
        this.stock = stock;
        this.writeSession = writeSession;
    }

    @PublicEndpoint
    @GetMapping("/documents")
    Chunk<ProbeDocument> list(
            @RequestParam(required = false) ProbeStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return documents.list(status, page, size);
    }

    @PublicEndpoint
    @PostMapping("/documents/{id}/approve")
    ResponseEntity<?> approve(@PathVariable UUID id, @Valid @RequestBody ApproveRequest request) {
        return respond(change.approve(id, request.version()));
    }

    @PublicEndpoint
    @PostMapping("/documents/{id}/rename")
    ResponseEntity<?> rename(@PathVariable UUID id, @Valid @RequestBody RenameRequest request) {
        return respond(change.rename(id, request.number(), request.version()));
    }

    @PublicEndpoint
    @PostMapping("/stock/issue")
    ResponseEntity<Void> issue(@Valid @RequestBody IssueRequest request) {
        var lines =
                request.lines().stream()
                        .map(line -> new StockLine(line.product(), line.quantity()))
                        .toList();
        writeSession.execute(() -> {
            stock.issue(lines);
            return true;
        });
        return ResponseEntity.noContent().build();
    }

    @PublicEndpoint
    @GetMapping("/failure")
    void fail() {
        throw new IllegalStateException("internal detail");
    }

    private static ResponseEntity<?> respond(Result<Long> result) {
        return switch (result) {
            case Result.Ok<Long>(var version) -> ResponseEntity.ok(new VersionResponse(version));
            case Result.Refused<Long>(var refusal) -> Problems.of(refusal);
        };
    }
}
