package vn.phsms.customers.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.customers.entity.EarlierMicrochipNumber;
import vn.phsms.customers.entity.MicrochipNumber;
import vn.phsms.customers.entity.Pet;
import vn.phsms.customers.entity.PetStatus;
import vn.phsms.customers.repository.EarlierMicrochipNumberRepository;
import vn.phsms.customers.repository.PetRepository;
import vn.phsms.shared.ClinicTime;
import vn.phsms.shared.DatabaseConstraint;
import vn.phsms.shared.DomainException;
import vn.phsms.staff.StaffFacade;

/**
 * The Microchips of Pets, as staff of any Clinic record, correct and look them up, and as Veterinarians implant them at
 * a Visit. Their numbers are never logged.
 */
@Service
public class MicrochipService {

    private static final Logger log = LoggerFactory.getLogger(MicrochipService.class);
    /** The unique index on the numbers of active Pets. */
    private static final DatabaseConstraint NUMBER_OF_ACTIVE_PET_CONSTRAINT =
            new DatabaseConstraint("pet_microchip_number_active_key");

    private final PetService petService;
    private final PetRepository pets;
    private final EarlierMicrochipNumberRepository earlierNumbers;
    private final StaffFacade staff;
    private final Clock clock;

    MicrochipService(
            PetService petService,
            PetRepository pets,
            EarlierMicrochipNumberRepository earlierNumbers,
            StaffFacade staff,
            Clock clock) {
        this.petService = petService;
        this.pets = pets;
        this.earlierNumbers = earlierNumbers;
        this.staff = staff;
        this.clock = clock;
    }

    /**
     * Records the Microchip this active Pet already carries. Fails with pet-not-found, with pet-not-active, with
     * pet-already-has-microchip, with implantation-date-in-future, with concurrent-modification when another change of
     * the Pet came first, and with duplicate-microchip when another active Pet has the number.
     */
    @Transactional
    public Pet record(UUID petId, MicrochipNumber number, @Nullable LocalDate implantedOn, UUID staffMemberId) {
        var pet = petService.get(petId);
        var taken = isTakenByAnotherThan(pet, number);
        pet.recordMicrochip(number, implantedOn, LocalDate.ofInstant(clock.instant(), ClinicTime.ZONE));
        if (taken) {
            throw duplicateMicrochip(null);
        }
        var recorded = save(pet);
        log.info("Staff member {} recorded the Microchip of Pet {}", staffMemberId, petId);
        return recorded;
    }

    /**
     * Records the Microchip this Veterinarian implanted now in this active Pet at this Visit of this Clinic, in the
     * transaction that bills it. One with another number is replaced for this reason, and its number is kept. One with
     * this number that staff recorded without a Visit becomes the implant. Fails with pet-not-found, with
     * pet-not-active, with pet-already-has-microchip when a Visit implanted this number in the Pet already, with
     * replacement-reason-required when the Pet has another number and no reason is given, with concurrent-modification
     * when another change of the Pet came first, and with duplicate-microchip when another active Pet has the number.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Pet implant(
            UUID petId,
            MicrochipNumber number,
            @Nullable String replacementReason,
            UUID visitId,
            UUID clinicId,
            UUID veterinarianId) {
        var pet = petService.get(petId);
        var taken = isTakenByAnotherThan(pet, number);
        var earlierNumber =
                pet.implantMicrochip(number, replacementReason, visitId, clinicId, veterinarianId, clock.instant());
        if (taken) {
            throw duplicateMicrochip(null);
        }
        // Not logged here: the caller logs it once it is billed.
        var implanted = save(pet);
        earlierNumber.ifPresent(earlierNumbers::save);
        return implanted;
    }

    /**
     * Gives the Microchip of this active Pet its correct number, if {@code expectedVersion} is still the version of the
     * Pet, and keeps the earlier one with this reason. Changes nothing when it has the number already. Fails with
     * pet-not-found, with pet-not-active, with pet-has-no-microchip, with concurrent-modification, and with
     * duplicate-microchip when another active Pet has the number.
     */
    @Transactional
    public Pet correctNumber(
            UUID petId, MicrochipNumber number, String reason, long expectedVersion, UUID staffMemberId) {
        var pet = petService.get(petId);
        var taken = isTakenByAnotherThan(pet, number);
        var earlierNumber = pet.correctMicrochipNumber(number, reason, staffMemberId, clock.instant(), expectedVersion);
        if (earlierNumber.isEmpty()) {
            return pet;
        }
        if (taken) {
            throw duplicateMicrochip(null);
        }
        var corrected = save(pet);
        earlierNumbers.save(earlierNumber.get());
        log.info("Staff member {} corrected the Microchip number of Pet {}", staffMemberId, petId);
        return corrected;
    }

    /**
     * The Pets whose Microchip has this number now, whoever their Customer is: the active one, if any, then those no
     * longer active, latest added first. Only for staff: a Customer reaches no Pet but their own.
     */
    @Transactional(readOnly = true)
    public List<Pet> findPets(MicrochipNumber number) {
        return pets.findByMicrochipNumber(number.digits());
    }

    /**
     * The numbers the Microchip of this Pet had before they were corrected or an implant replaced it, latest replaced
     * first; fails with pet-not-found. Only for staff: a Customer reads the current number of their own Pets only.
     */
    @Transactional(readOnly = true)
    public List<NamedEarlierMicrochipNumber> earlierNumbersOf(UUID petId) {
        petService.get(petId);
        var found = earlierNumbers.findByPetIdOrderByReplacedAtDescId(petId);
        var usernames = staff.usernames(found.stream()
                .map(EarlierMicrochipNumber::replacedBy)
                .distinct()
                .toList());
        return found.stream()
                .map(earlierNumber ->
                        new NamedEarlierMicrochipNumber(earlierNumber, usernames.get(earlierNumber.replacedBy())))
                .toList();
    }

    /** Read before the Pet is changed, because a query afterwards would write the change first. */
    private boolean isTakenByAnotherThan(Pet pet, MicrochipNumber number) {
        return pets.existsByMicrochipNumberAndStatusAndIdNot(number.digits(), PetStatus.ACTIVE, pet.id());
    }

    /** Saves the Pet with its new number; fails with duplicate-microchip when another active Pet just got it. */
    private Pet save(Pet pet) {
        try {
            // Flushed now, so the returned Pet carries its new version.
            return pets.saveAndFlush(pet);
        } catch (DataIntegrityViolationException e) {
            if (NUMBER_OF_ACTIVE_PET_CONSTRAINT.isViolatedBy(e)) {
                // Another request gave the number to its Pet between the check and the update.
                throw duplicateMicrochip(e);
            }
            throw e;
        }
    }

    /** The number is left out of the message: problem details are logged. */
    private static DomainException duplicateMicrochip(@Nullable Exception cause) {
        var code = "duplicate-microchip";
        var message = "Another active Pet already has a Microchip with this number";
        return cause == null
                ? new DomainException(code, HttpStatus.CONFLICT, message)
                : new DomainException(code, HttpStatus.CONFLICT, message, cause);
    }
}
