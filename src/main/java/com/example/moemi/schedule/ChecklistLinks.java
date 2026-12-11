package com.example.moemi.schedule;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.moemi.checklist.Checklist;
import com.example.moemi.checklist.ChecklistRepository;
import com.example.moemi.schedule.dto.ChecklistSummary;

import lombok.RequiredArgsConstructor;

/**
 * Finds the feature 2 checklist opened for each schedule occurrence (checklists store a schedule id),
 * and removes those whose schedule occurrence no longer exists.
 */
@Component
@RequiredArgsConstructor
public class ChecklistLinks {

    private final ChecklistRepository checklistRepository;

    /** Checklists of the device on the given dates, by date and schedule id. */
    @Transactional(readOnly = true)
    public Map<Key, ChecklistSummary> find(String deviceId, Collection<LocalDate> dates) {
        Map<Key, ChecklistSummary> links = new HashMap<>();
        if (dates.isEmpty()) {
            return links;
        }
        for (Checklist checklist : checklistRepository.findByDeviceIdAndDateInOrderByIdAsc(deviceId, dates)) {
            if (checklist.getScheduleId() != null) {
                links.putIfAbsent(new Key(checklist.getDate(), checklist.getScheduleId()), ChecklistSummary.from(checklist));
            }
        }
        return links;
    }

    /** Deletes every checklist opened for the schedule; used when the schedule is deleted. */
    @Transactional
    public void deleteAll(String deviceId, Long scheduleId) {
        checklistRepository.deleteAll(checklistRepository.findByDeviceIdAndScheduleId(deviceId, scheduleId));
    }

    /** Deletes the schedule's checklists on dates it no longer occurs on, after its date or repetition changed. */
    @Transactional
    public void deleteOrphaned(Schedule schedule) {
        List<Checklist> orphaned = checklistRepository.findByDeviceIdAndScheduleId(schedule.getDeviceId(), schedule.getId())
                .stream()
                .filter(checklist -> !schedule.occursOn(checklist.getDate()))
                .toList();
        checklistRepository.deleteAll(orphaned);
    }

    public record Key(LocalDate date, Long scheduleId) {

        public static Key of(Occurrence occurrence) {
            return new Key(occurrence.date(), occurrence.schedule().getId());
        }
    }
}
