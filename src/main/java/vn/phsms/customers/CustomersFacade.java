package vn.phsms.customers;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vn.phsms.customers.entity.MicrochipNumber;
import vn.phsms.customers.entity.PhoneNumber;
import vn.phsms.customers.service.CustomerService;
import vn.phsms.customers.service.MicrochipService;
import vn.phsms.customers.service.PetService;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.Species;

/** What other modules may ask of the customers module. */
@Service
public class CustomersFacade {

    private static final Logger log = LoggerFactory.getLogger(CustomersFacade.class);

    private final CustomerService customers;
    private final PetService pets;
    private final MicrochipService microchips;

    CustomersFacade(CustomerService customers, PetService pets, MicrochipService microchips) {
        this.customers = customers;
        this.pets = pets;
        this.microchips = microchips;
    }

    /**
     * The id of the Customer Account of the Customer with this phone number, which Firebase verified. The account
     * attaches to the Customer who already has the number, so they keep their Pets and history; the Customer and the
     * account are created when they do not exist yet.
     */
    public UUID customerAccountIdFor(String verifiedPhoneNumber) {
        var phoneNumber = PhoneNumber.parse(verifiedPhoneNumber);
        try {
            return customers.findOrOpenCustomerAccount(phoneNumber).id();
        } catch (DataIntegrityViolationException raced) {
            // The violation is not logged: its message holds the phone number.
            log.info("A concurrent sign-in created the Customer or Customer Account first; using theirs");
            try {
                return customers.findOrOpenCustomerAccount(phoneNumber).id();
            } catch (RuntimeException retryFailure) {
                retryFailure.addSuppressed(raced);
                throw retryFailure;
            }
        }
    }

    /**
     * The id of the Customer of this Customer Account, after checking that they may book for this Pet: it fails with
     * pet-not-found when there is no such Pet or it is another Customer's, and with pet-not-active when the Pet is
     * deceased or no longer owned.
     */
    public UUID customerBookingFor(UUID customerAccountId, UUID petId) {
        var pet = pets.getOwn(customerAccountId, petId);
        pet.requireActive();
        return pet.customerId();
    }

    /**
     * Checks that the Customer of this Customer Account owns this Pet, active or not, so they may read its history: it
     * fails with pet-not-found when there is no such Pet or it is another Customer's.
     */
    public void requireOwnPet(UUID customerAccountId, UUID petId) {
        pets.getOwn(customerAccountId, petId);
    }

    /**
     * The id of the Customer of this Pet, whoever they are: it fails with pet-not-found when there is no such Pet, and
     * with pet-not-active when the Pet is deceased or no longer owned. Only for staff: a Customer reaches no Pet but
     * their own.
     */
    public UUID customerOfActivePet(UUID petId) {
        var pet = pets.get(petId);
        pet.requireActive();
        return pet.customerId();
    }

    /**
     * Checks that this Pet exists, active or not: it fails with pet-not-found otherwise. Only for staff: a Customer
     * reaches no Pet but their own.
     */
    public void requirePet(UUID petId) {
        pets.get(petId);
    }

    /**
     * The species of this Pet, active or not: it fails with pet-not-found when there is no such Pet. Only for staff: a
     * Customer reaches no Pet but their own.
     */
    public Species petSpecies(UUID petId) {
        return pets.get(petId).species();
    }

    /**
     * What a Health Certificate says about this Pet and its Customer, as they are now. Fails with pet-not-found when
     * there is no such Pet, with pet-not-active when it is deceased or no longer owned, and with
     * customer-name-not-given for a Customer who signed up in the app and has not given a name yet. Only for staff, and
     * never logged.
     */
    public PetToCertify petToCertify(UUID petId) {
        var pet = pets.get(petId);
        pet.requireActive();
        var customer = customers.get(pet.customerId());
        var customerName = customer.name()
                .orElseThrow(() -> new DomainException(
                        "customer-name-not-given",
                        HttpStatus.CONFLICT,
                        "The Customer " + customer.id() + " has not given the name a Health Certificate shows"));
        return new PetToCertify(
                pet.name(),
                pet.species(),
                pet.breed().orElse(null),
                pet.sex().orElse(null),
                pet.dateOfBirth().orElse(null),
                pet.microchip().map(microchip -> microchip.number().digits()).orElse(null),
                customerName,
                customer.phoneNumber().e164(),
                customer.address().orElse(null));
    }

    /**
     * Records the Microchip this Veterinarian implanted now in this Pet at this Visit of this Clinic, in the caller's
     * transaction. The caller checks the Visit. One with another number is replaced for this reason, and its number is
     * kept. One with this number that staff recorded without a Visit becomes the implant. Fails with
     * invalid-microchip-number unless it has exactly 15 digits, with pet-not-found, with pet-not-active when the Pet is
     * deceased or no longer owned, with pet-already-has-microchip when a Visit implanted this number in the Pet
     * already, with replacement-reason-required when the Pet has another number and no reason is given, with
     * concurrent-modification when another change of the Pet came first, and with duplicate-microchip when another
     * active Pet has the number.
     */
    public ImplantedMicrochip implantMicrochip(
            UUID petId,
            String number,
            @Nullable String replacementReason,
            UUID visitId,
            UUID clinicId,
            UUID veterinarianId) {
        var implanted = microchips
                .implant(petId, new MicrochipNumber(number), replacementReason, visitId, clinicId, veterinarianId)
                .microchip()
                .orElseThrow();
        return new ImplantedMicrochip(
                visitId, petId, number, implanted.implantedOn().orElseThrow());
    }

    /** The id of the Customer of this Customer Account; fails as unauthenticated when the account does not exist. */
    public UUID customerIdOf(UUID customerAccountId) {
        return customers.getByCustomerAccount(customerAccountId).id();
    }

    /**
     * The id of the Customer of this Customer Account, which stays open until the transaction of the caller ends; fails
     * as unauthenticated when the account does not exist.
     */
    public UUID holdCustomerOf(UUID customerAccountId) {
        return customers.holdByCustomerAccount(customerAccountId).id();
    }

    /** The current name of each of these Customers by their id, leaving out those who have not given one yet. */
    public Map<UUID, String> customerNames(Collection<UUID> customerIds) {
        return customers.namesOf(customerIds);
    }

    /** The phone number of each of these Customers by their id, in E.164 form. Only for staff, and never logged. */
    public Map<UUID, String> phoneNumbers(Collection<UUID> customerIds) {
        return customers.phoneNumbersOf(customerIds);
    }

    /** The current name of each of these Pets that is active by its id: the others get no reminders. */
    public Map<UUID, String> activePetNames(Collection<UUID> petIds) {
        return pets.namesOfActive(petIds);
    }

    /** The current name of each of these Pets by its id, active or not. */
    public Map<UUID, String> petNames(Collection<UUID> petIds) {
        return pets.namesOf(petIds);
    }
}
