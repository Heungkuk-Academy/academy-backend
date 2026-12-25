package com.heungkuk.academy.domain.reservation.repository;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.heungkuk.academy.domain.reservation.entity.ClassroomReservation;
import com.heungkuk.academy.domain.reservation.entity.Reservation;

public interface ClassroomReservationRepository extends JpaRepository<ClassroomReservation, Long> {
       List<ClassroomReservation> findByReservation(Reservation reservation);

       void deleteByReservation(Reservation reservation);

       @Query("SELECT COUNT(c) > 0 FROM ClassroomReservation c " + "WHERE c.classroom = :classroom "
                     + "AND c.reservedDate = :date " + "AND c.reservation.status != '취소'")
       boolean existsConflict(@Param("classroom") String classroom, @Param("date") LocalDate date);


       List<ClassroomReservation> findByReservationIn(List<Reservation> reservations);

       /** 대시보드용 오늘 예약된 강의실 (취소 제외). 예약을 JOIN FETCH로 함께 가져와 추가 쿼리가 없다 */
       @Query("SELECT c FROM ClassroomReservation c JOIN FETCH c.reservation r WHERE c.reservedDate = :today AND r.status != '취소'")
       List<ClassroomReservation> findTodayClassrooms(@Param("today") LocalDate today);

}
