package vn.phsms.customers.controller;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.customers.dto.CustomerResponse;
import vn.phsms.customers.dto.EditCustomerDetailsRequest;
import vn.phsms.customers.entity.Customer;
import vn.phsms.customers.service.CustomerService;
import vn.phsms.shared.CurrentActor;

/** The signed-in Customer's own record. */
@RestController
@RequestMapping("/api/v1/customers/me")
class CurrentCustomerController {

    private final CustomerService customers;
    private final CurrentActor currentActor;

    CurrentCustomerController(CustomerService customers, CurrentActor currentActor) {
        this.customers = customers;
        this.currentActor = currentActor;
    }

    @GetMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    CustomerResponse currentCustomer() {
        return ofSignedInCustomer(
                customers.getByCustomerAccount(currentActor.get().id()));
    }

    /** Replaces the Customer's name and contact details; their phone number stays as it is. */
    @PutMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    CustomerResponse editDetails(@Valid @RequestBody EditCustomerDetailsRequest request) {
        return ofSignedInCustomer(customers.editDetailsByCustomerAccount(
                currentActor.get().id(), request.name(), request.email(), request.address(), request.version()));
    }

    /** A signed-in Customer acts through their Customer Account, so they have one. */
    private static CustomerResponse ofSignedInCustomer(Customer customer) {
        return CustomerResponse.of(customer, true);
    }
}
