package vn.phsms.clinics.controller;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import vn.phsms.clinics.dto.AddClosureDayRequest;
import vn.phsms.clinics.dto.ClosureDayResponse;
import vn.phsms.clinics.service.ClosureDayService;

/** A Clinic's Closure Days: every staff member may read them; only Admins may add or remove them. */
@RestController
@RequestMapping("/api/v1/clinics/{id}/closure-days")
class ClosureDayController {

    private final ClosureDayService closureDays;

    ClosureDayController(ClosureDayService closureDays) {
        this.closureDays = closureDays;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    ResponseEntity<ClosureDayResponse> add(@PathVariable UUID id, @Valid @RequestBody AddClosureDayRequest request) {
        var closureDay = closureDays.add(id, request.date());
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{date}")
                .buildAndExpand(closureDay.date())
                .toUri();
        return ResponseEntity.created(location).body(ClosureDayResponse.of(closureDay));
    }

    @DeleteMapping("/{date}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    void remove(@PathVariable UUID id, @PathVariable LocalDate date) {
        closureDays.remove(id, date);
    }

    /** Every Closure Day of the Clinic, earliest first. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    List<ClosureDayResponse> list(@PathVariable UUID id) {
        return closureDays.list(id).stream().map(ClosureDayResponse::of).toList();
    }
}
