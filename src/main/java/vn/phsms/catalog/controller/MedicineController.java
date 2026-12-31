package vn.phsms.catalog.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import vn.phsms.catalog.dto.CreateMedicineRequest;
import vn.phsms.catalog.dto.EditMedicineRequest;
import vn.phsms.catalog.dto.MedicineResponse;
import vn.phsms.catalog.service.MedicineService;

/** The medicine catalog: staff read it; only Admins change it. */
@RestController
@RequestMapping("/api/v1/medicines")
class MedicineController {

    private final MedicineService medicines;

    MedicineController(MedicineService medicines) {
        this.medicines = medicines;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    ResponseEntity<MedicineResponse> create(@Valid @RequestBody CreateMedicineRequest request) {
        var medicine = medicines.create(request.name(), request.price());
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(medicine.id())
                .toUri();
        return ResponseEntity.created(location).body(MedicineResponse.of(medicine));
    }

    /** Every Medicine, active or not, ordered by name. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    List<MedicineResponse> list() {
        return medicines.list().stream().map(MedicineResponse::of).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    MedicineResponse get(@PathVariable UUID id) {
        return MedicineResponse.of(medicines.get(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    MedicineResponse edit(@PathVariable UUID id, @Valid @RequestBody EditMedicineRequest request) {
        return MedicineResponse.of(medicines.edit(id, request.name(), request.price(), request.version()));
    }

    /** The Medicine stays readable, flagged inactive, and can no longer be prescribed. */
    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    MedicineResponse deactivate(@PathVariable UUID id) {
        return MedicineResponse.of(medicines.deactivate(id));
    }
}
