package com.example.moemi.schedule;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ScheduleRepository extends JpaRepository<Schedule, Long> {

    Optional<Schedule> findByIdAndDeviceId(Long id, String deviceId);

    /**
     * Schedules that can have an occurrence from {@code from} to {@code to}: one-off schedules on those
     * dates, and series that start by {@code to} and have not ended before {@code from}. The caller still
     * checks each date with {@link Schedule#occursOn}.
     */
    @Query("""
            select s from Schedule s
            where s.deviceId = :deviceId and s.date <= :to
              and (s.date >= :from
                   or (s.repeatType <> com.example.moemi.schedule.RepeatType.NONE
                       and (s.repeatUntil is null or s.repeatUntil >= :from)))
            """)
    List<Schedule> findCandidates(@Param("deviceId") String deviceId, @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}
