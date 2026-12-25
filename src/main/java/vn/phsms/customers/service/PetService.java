package vn.phsms.customers.service;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.customers.entity.Customer;
import vn.phsms.customers.entity.Pet;
import vn.phsms.customers.entity.PetDetails;
import vn.phsms.customers.entity.PetStatus;
import vn.phsms.customers.repository.PetRepository;
import vn.phsms.shared.CurrentActor;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.Role;

/**
 * Pets, as their Customer and Customer Service Staff of any Clinic reach them, and as Veterinarians and Admins read
 * them. Their Microchips, which Veterinarians record too, are changed by {@link MicrochipService}. A Customer reaches
 * only their own Pets: another Customer's Pet is not found for them, so they cannot even learn that it exists.
 */
@Service
public class PetService {

    private static final Logger log = LoggerFactory.getLogger(PetService.class);

    private final PetRepository pets;
    private final CustomerService customers;
    private final CurrentActor currentActor;
    private final Clock clock;

    PetService(PetRepository pets, CustomerService customers, CurrentActor currentActor, Clock clock) {
        this.pets = pets;
        this.customers = customers;
        this.currentActor = currentActor;
        this.clock = clock;
    }

    /** Adds a Pet to the Customer of this Customer Account. */
    @Transactional
    public Pet addOwn(UUID customerAccountId, PetDetails details) {
        return add(customers.holdByCustomerAccount(customerAccountId), details);
    }

    /** The active Pets of the Customer of this Customer Account, oldest added first. */
    @Transactional(readOnly = true)
    public List<Pet> listOwn(UUID customerAccountId) {
        return activePetsOf(customers.getByCustomerAccount(customerAccountId));
    }

    /**
     * The Pet with this id of the Customer of this Customer Account, active or not; fails with pet-not-found when there
     * is none or it is another Customer's.
     */
    @Transactional(readOnly = true)
    public Pet getOwn(UUID customerAccountId, UUID id) {
        var customer = customers.getByCustomerAccount(customerAccountId);
        return pets.findById(id)
                .filter(pet -> pet.customerId().equals(customer.id()))
                .orElseThrow(() -> petNotFound(id));
    }

    /** The name of each of these Pets by its id, whoever their Customer is. */
    @Transactional(readOnly = true)
    public Map<UUID, String> namesOf(Collection<UUID> ids) {
        return pets.findAllById(ids).stream().collect(Collectors.toMap(Pet::id, Pet::name));
    }

    /** The name of each of these Pets that is active by its id, whoever their Customer is. */
    @Transactional(readOnly = true)
    public Map<UUID, String> namesOfActive(Collection<UUID> ids) {
        return pets.findByIdInAndStatus(ids, PetStatus.ACTIVE).stream().collect(Collectors.toMap(Pet::id, Pet::name));
    }

    /** Adds a Pet to this Customer, who may have no Customer Account; fails as {@link CustomerService#hold} does. */
    @Transactional
    public Pet addToCustomer(UUID customerId, PetDetails details) {
        return add(customers.hold(customerId), details);
    }

    /** The active Pets of this Customer, oldest added first; fails as {@link CustomerService#get} does. */
    @Transactional(readOnly = true)
    public List<Pet> listOfCustomer(UUID customerId) {
        return activePetsOf(customers.get(customerId));
    }

    /** The Pet with this id; fails with pet-not-found when there is none or it is another Customer's. */
    @Transactional(readOnly = true)
    public Pet get(UUID id) {
        return pets.findById(id).filter(this::reachableByCurrentActor).orElseThrow(() -> petNotFound(id));
    }

    /** Replaces the Pet's details, if {@code expectedVersion} is still its own. */
    @Transactional
    public Pet edit(UUID id, PetDetails details, long expectedVersion) {
        var pet = get(id);
        pet.edit(details, expectedVersion);
        // Flushed now, so the returned Pet carries its new version.
        var edited = pets.saveAndFlush(pet);
        log.info("Edited Pet {}", pet.id());
        return edited;
    }

    /** Shows the photo with this key in object storage for the Pet, if {@code expectedVersion} is still its own. */
    @Transactional
    public Pet attachPhoto(UUID id, String photoKey, long expectedVersion) {
        var pet = get(id);
        pet.attachPhoto(photoKey, expectedVersion);
        var changed = pets.saveAndFlush(pet);
        log.info("Attached a photo to Pet {}", pet.id());
        return changed;
    }

    /** Marks the Pet as deceased, which leaves it out of the lists of active Pets. */
    @Transactional
    public Pet markDeceased(UUID id) {
        var pet = get(id);
        pet.markDeceased();
        var marked = pets.saveAndFlush(pet);
        log.info("Marked Pet {} as deceased", pet.id());
        return marked;
    }

    /** Marks the Pet as no longer owned by its Customer, which leaves it out of the lists of active Pets. */
    @Transactional
    public Pet markNoLongerOwned(UUID id) {
        var pet = get(id);
        pet.markNoLongerOwned();
        var marked = pets.saveAndFlush(pet);
        log.info("Marked Pet {} as no longer owned", pet.id());
        return marked;
    }

    private boolean reachableByCurrentActor(Pet pet) {
        var actor = currentActor.get();
        if (actor.role() != Role.CUSTOMER) {
            return true;
        }
        return customers.getByCustomerAccount(actor.id()).id().equals(pet.customerId());
    }

    /** Adds a Pet to this held Customer, who could otherwise be deleted meanwhile for having none. */
    private Pet add(Customer customer, PetDetails details) {
        var pet = pets.saveAndFlush(Pet.of(customer, details, clock.instant()));
        log.info("Added Pet {} of Customer {}", pet.id(), customer.id());
        return pet;
    }

    private List<Pet> activePetsOf(Customer customer) {
        return pets.findByCustomerIdAndStatusOrderByCreatedAt(customer.id(), PetStatus.ACTIVE);
    }

    private static DomainException petNotFound(UUID id) {
        return new DomainException("pet-not-found", HttpStatus.NOT_FOUND, "No Pet has the id " + id);
    }
}
