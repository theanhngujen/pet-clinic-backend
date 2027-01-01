package com.phs.scheduling.service;

import com.phs.scheduling.entity.TimeSlot;

/** A Time Slot a Clinic offers for a Service Category, and how many more Appointments it accepts. */
public record OfferedTimeSlot(TimeSlot timeSlot, int remainingCapacity) {}
