package vn.phsms.customers.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import vn.phsms.customers.dto.CreateCustomerRequest;
import vn.phsms.customers.dto.CustomerResponse;
import vn.phsms.customers.entity.Customer;
import vn.phsms.customers.entity.PhoneNumber;
import vn.phsms.customers.service.CustomerService;

/**
 * Customers as Customer Service Staff at any Clinic serve them and Admins read them: Customers are shared by every
 * Clinic.
 */
@RestController
@RequestMapping("/api/v1/customers")
class CustomerController {

    private final CustomerService customers;

    CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    /** Creates a Customer without a Customer Account, for someone who phones or walks in without the app. */
    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    ResponseEntity<CustomerResponse> create(@Valid @RequestBody CreateCustomerRequest request) {
        var customer = customers.create(request.name(), PhoneNumber.parse(request.phoneNumber()));
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(customer.id())
                .toUri();
        return ResponseEntity.created(location).body(toResponse(customer));
    }

    /** The Customer with this phone number, given in any common format: none or one, since phone numbers are unique. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF')")
    List<CustomerResponse> findByPhoneNumber(@RequestParam @NotBlank @Size(max = 32) String phoneNumber) {
        return customers.findByPhoneNumber(PhoneNumber.parse(phoneNumber)).map(this::toResponse).stream()
                .toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF')")
    CustomerResponse get(@PathVariable UUID id) {
        return toResponse(customers.get(id));
    }

    private CustomerResponse toResponse(Customer customer) {
        return CustomerResponse.of(customer, customers.hasCustomerAccount(customer));
    }
}
