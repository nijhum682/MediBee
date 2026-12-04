package com.medibee.webapp.directory;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.DayOfWeek;
import java.time.LocalTime;

public class ScheduleSlotForm {

    @NotNull(message = "Day of week is required.")
    private DayOfWeek dayOfWeek = DayOfWeek.MONDAY;

    @NotNull(message = "Start time is required.")
    private LocalTime startTime = LocalTime.of(9, 0);

    @NotNull(message = "End time is required.")
    private LocalTime endTime = LocalTime.of(13, 0);

    @NotNull(message = "Slot duration is required.")
    @Min(value = 5, message = "Slot duration must be at least 5 minutes.")
    @Max(value = 180, message = "Slot duration must be at most 180 minutes.")
    private Integer slotDurationMinutes = 20;

    @NotNull(message = "Maximum patients is required.")
    @Min(value = 1, message = "Maximum patients must be at least 1.")
    @Max(value = 200, message = "Maximum patients must be at most 200.")
    private Integer maxPatients = 12;

    @Size(max = 80, message = "Room must be at most 80 characters.")
    private String room;

    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    public void setDayOfWeek(DayOfWeek dayOfWeek) {
        this.dayOfWeek = dayOfWeek;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public Integer getSlotDurationMinutes() {
        return slotDurationMinutes;
    }

    public void setSlotDurationMinutes(Integer slotDurationMinutes) {
        this.slotDurationMinutes = slotDurationMinutes;
    }

    public Integer getMaxPatients() {
        return maxPatients;
    }

    public void setMaxPatients(Integer maxPatients) {
        this.maxPatients = maxPatients;
    }

    public String getRoom() {
        return room;
    }

    public void setRoom(String room) {
        this.room = room;
    }
}
