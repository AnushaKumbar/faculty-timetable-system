package com.team13.timetable.e4.controller;

import com.team13.timetable.common.dto.FacultySubjectEligibilityDto;
import com.team13.timetable.common.dto.FacultySubjectEligibilityRequest;
import com.team13.timetable.e4.security.ApiPrincipal;
import com.team13.timetable.e4.service.FacultySubjectEligibilityService;
import com.team13.timetable.e4.service.TermScheduleInvalidationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.List;
import java.util.Map;

/** Read-only HOD directories backed by the department's MySQL master data. */
@RestController
@RequestMapping("/api/hod/directory")
@PreAuthorize("hasRole('ADMIN_HOD')")
public class HodDirectoryController {
    private final JdbcTemplate jdbc;
    private final FacultySubjectEligibilityService eligibility;
    private final TermScheduleInvalidationService scheduleInvalidation;

    public HodDirectoryController(JdbcTemplate jdbc, FacultySubjectEligibilityService eligibility,
                                  TermScheduleInvalidationService scheduleInvalidation) {
        this.jdbc = jdbc;
        this.eligibility = eligibility;
        this.scheduleInvalidation = scheduleInvalidation;
    }

    @GetMapping("/eligibility")
    public List<FacultySubjectEligibilityDto> eligibility(@AuthenticationPrincipal ApiPrincipal actor) {
        return eligibility.list(actor.departmentId());
    }

    @PostMapping("/eligibility")
    public FacultySubjectEligibilityDto addEligibility(@AuthenticationPrincipal ApiPrincipal actor,
                                                       @Valid @RequestBody FacultySubjectEligibilityRequest request) {
        return eligibility.add(actor.departmentId(), request, actor);
    }

    @DeleteMapping("/eligibility/{facultyId}/{subjectId}")
    public void removeEligibility(@AuthenticationPrincipal ApiPrincipal actor, @PathVariable long facultyId,
                                  @PathVariable long subjectId) {
        eligibility.remove(actor.departmentId(), facultyId, subjectId, actor);
    }

    @GetMapping("/faculty")
    public List<Map<String, Object>> faculty(@AuthenticationPrincipal ApiPrincipal actor) {
        return jdbc.queryForList("""
                SELECT id, faculty_code AS facultyCode, display_name AS displayName,email,phone,designation,specialization,active
                FROM faculty WHERE department_id = ? ORDER BY display_name
                """, actor.departmentId());
    }

    @GetMapping("/subjects")
    public List<Map<String, Object>> subjects(@AuthenticationPrincipal ApiPrincipal actor) {
        return jdbc.queryForList("""
                SELECT id, subject_code AS subjectCode, name,short_name AS shortName,year_no AS yearNo,
                       subject_type AS subjectType,required_consecutive_periods AS requiredConsecutivePeriods,required_room_type AS requiredRoomType,active
                FROM subject WHERE department_id = ? ORDER BY year_no, subject_code
                """, actor.departmentId());
    }

    @GetMapping("/divisions")
    public List<Map<String, Object>> divisions(@AuthenticationPrincipal ApiPrincipal actor) {
        return jdbc.queryForList("""
                SELECT id, year_no AS yearNo, division_code AS divisionCode, strength, active
                FROM division WHERE department_id = ? ORDER BY year_no, division_code
                """, actor.departmentId());
    }

    @GetMapping("/rooms")
    public List<Map<String, Object>> rooms(@AuthenticationPrincipal ApiPrincipal actor) {
        return jdbc.queryForList("""
                SELECT id, room_code AS roomCode, name, room_type AS roomType, capacity,building,equipment,active
                FROM room WHERE department_id = ? ORDER BY room_type, room_code
                """, actor.departmentId());
    }

    @PostMapping("/faculty")
    @Transactional
    public Map<String, Object> addFaculty(@AuthenticationPrincipal ApiPrincipal actor, @Valid @RequestBody FacultyRequest request) {
        jdbc.update("INSERT INTO faculty (department_id, faculty_code, display_name,email,phone,designation,specialization,active) VALUES (?, ?, ?, ?, ?, ?, ?, TRUE)",
                actor.departmentId(), request.facultyCode().trim(), request.displayName().trim(),request.email(),request.phone(),request.designation(),request.specialization());
        Map<String,Object> result = jdbc.queryForMap("SELECT id, faculty_code AS facultyCode, display_name AS displayName,email,phone,designation,specialization,active FROM faculty WHERE department_id=? AND faculty_code=?",
                actor.departmentId(), request.facultyCode().trim());
        audit(actor, "FACULTY_CREATED", "FACULTY", result.get("id")); return result;
    }

    @PostMapping("/subjects")
    @Transactional
    public Map<String, Object> addSubject(@AuthenticationPrincipal ApiPrincipal actor, @Valid @RequestBody SubjectRequest request) {
        int consecutive=normalizeSubjectBlockLength(request.subjectType(),request.requiredConsecutivePeriods());
        String roomType=request.requiredRoomType()==null||request.requiredRoomType().isBlank()?("LAB".equals(request.subjectType())?"LAB":"CLASSROOM"):request.requiredRoomType();
        if(!List.of("CLASSROOM","LAB").contains(roomType))throw new IllegalArgumentException("Required room type is invalid.");
        jdbc.update("INSERT INTO subject (department_id, subject_code, name,short_name,year_no,subject_type,required_consecutive_periods,required_room_type,active) VALUES (?, ?, ?, ?, ?, ?, ?, ?, TRUE)",
                actor.departmentId(), request.subjectCode().trim(), request.name().trim(),request.shortName(),request.yearNo(),request.subjectType(),consecutive,roomType);
        Map<String,Object> result = jdbc.queryForMap("SELECT id, subject_code AS subjectCode,name,short_name AS shortName,year_no AS yearNo,subject_type AS subjectType,required_consecutive_periods AS requiredConsecutivePeriods,required_room_type AS requiredRoomType,active FROM subject WHERE department_id=? AND subject_code=?",
                actor.departmentId(), request.subjectCode().trim());
        audit(actor, "SUBJECT_CREATED", "SUBJECT", result.get("id")); return result;
    }

    @PostMapping("/divisions")
    @Transactional
    public Map<String, Object> addDivision(@AuthenticationPrincipal ApiPrincipal actor, @Valid @RequestBody DivisionRequest request) {
        jdbc.update("INSERT INTO division (department_id, year_no, division_code, strength, active) VALUES (?, ?, ?, ?, TRUE)",
                actor.departmentId(), request.yearNo(), request.divisionCode().trim(), request.strength());
        Map<String,Object> result = jdbc.queryForMap("SELECT id, year_no AS yearNo, division_code AS divisionCode, strength, active FROM division WHERE department_id=? AND year_no=? AND division_code=?",
                actor.departmentId(), request.yearNo(), request.divisionCode().trim());
        audit(actor, "DIVISION_CREATED", "DIVISION", result.get("id")); return result;
    }

    @PostMapping("/rooms")
    @Transactional
    public Map<String, Object> addRoom(@AuthenticationPrincipal ApiPrincipal actor, @Valid @RequestBody RoomRequest request) {
        jdbc.update("INSERT INTO room (department_id, room_code, name, room_type, capacity,building,equipment,active) VALUES (?, ?, ?, ?, ?, ?, ?, TRUE)",
                actor.departmentId(), request.roomCode().trim(), request.name().trim(), request.roomType(), request.capacity(),request.building(),request.equipment());
        Map<String,Object> result = jdbc.queryForMap("SELECT id, room_code AS roomCode, name, room_type AS roomType, capacity,building,equipment,active FROM room WHERE department_id=? AND room_code=?",
                actor.departmentId(), request.roomCode().trim());
        audit(actor, "ROOM_CREATED", "ROOM", result.get("id")); return result;
    }

    @PutMapping("/{kind}/{id}/active")
    @Transactional
    public void setActive(@AuthenticationPrincipal ApiPrincipal actor, @PathVariable String kind, @PathVariable long id,
                          @RequestBody ActiveRequest request) {
        String table = switch (kind) { case "faculty" -> "faculty"; case "subjects" -> "subject"; case "divisions" -> "division"; case "rooms" -> "room"; default -> throw new IllegalArgumentException("Unknown directory category."); };
        int changed = jdbc.update("UPDATE " + table + " SET active=? WHERE id=? AND department_id=?", request.active(), id, actor.departmentId());
        if (changed == 0) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Directory record not found.");
        if ("subjects".equals(kind)) scheduleInvalidation.invalidateForDepartmentConstraintChange(actor.departmentId());
        audit(actor, "DIRECTORY_STATUS_CHANGED", kind.toUpperCase(), id);
    }

    @PutMapping("/{kind}/{id}")
    @Transactional
    public void updateRecord(@AuthenticationPrincipal ApiPrincipal actor, @PathVariable String kind, @PathVariable long id,
                             @RequestBody DirectoryUpdate request) {
        if (request.code() == null || request.code().isBlank() || request.name() == null || request.name().isBlank())
            throw new IllegalArgumentException("Code and name are required.");
        int changed = switch (kind) {
            case "faculty" -> jdbc.update("UPDATE faculty SET faculty_code=?, display_name=?,email=?,phone=?,designation=?,specialization=? WHERE id=? AND department_id=?",
                    request.code().trim(), request.name().trim(),request.email(),request.phone(),request.designation(),request.specialization(), id, actor.departmentId());
            case "subjects" -> {
                if (request.yearNo() < 1 || request.yearNo() > 4) throw new IllegalArgumentException("Subject year is invalid.");
                int consecutive=normalizeSubjectBlockLength(request.type(),request.requiredConsecutivePeriods());
                String requiredRoom=request.requiredRoomType()==null||request.requiredRoomType().isBlank()?("LAB".equals(request.type())?"LAB":"CLASSROOM"):request.requiredRoomType();
                if(!List.of("CLASSROOM","LAB").contains(requiredRoom))throw new IllegalArgumentException("Required room type is invalid.");
                yield jdbc.update("UPDATE subject SET subject_code=?, name=?,short_name=?, year_no=?, subject_type=?,required_consecutive_periods=?,required_room_type=? WHERE id=? AND department_id=?",
                        request.code().trim(), request.name().trim(),request.shortName(), request.yearNo(), request.type(),consecutive,requiredRoom, id, actor.departmentId());
            }
            case "divisions" -> {
                if (request.yearNo() < 1 || request.yearNo() > 4 || request.capacity() < 1) throw new IllegalArgumentException("Division year or student strength is invalid.");
                yield jdbc.update("UPDATE division SET division_code=?, year_no=?, strength=? WHERE id=? AND department_id=?",
                        request.code().trim(), request.yearNo(), request.capacity(), id, actor.departmentId());
            }
            case "rooms" -> {
                if (request.capacity() < 1 || !List.of("CLASSROOM", "LAB").contains(request.type())) throw new IllegalArgumentException("Room capacity or type is invalid.");
                yield jdbc.update("UPDATE room SET room_code=?, name=?, room_type=?, capacity=?,building=?,equipment=? WHERE id=? AND department_id=?",
                        request.code().trim(), request.name().trim(), request.type(), request.capacity(),request.building(),request.equipment(), id, actor.departmentId());
            }
            default -> throw new IllegalArgumentException("Unknown directory category.");
        };
        if (changed == 0) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Directory record not found.");
        if ("subjects".equals(kind)) scheduleInvalidation.invalidateForDepartmentConstraintChange(actor.departmentId());
        audit(actor, "DIRECTORY_UPDATED", kind.toUpperCase(), id);
    }

    private void audit(ApiPrincipal actor, String action, String entityType, Object entityId) {
        jdbc.update("INSERT INTO audit_log (department_id, actor_user_id, action, entity_type, entity_id) VALUES (?, ?, ?, ?, ?)",
                actor.departmentId(), actor.userId(), action, entityType, String.valueOf(entityId));
    }

    private static int normalizeSubjectBlockLength(String subjectType,int consecutivePeriods) {
        if (consecutivePeriods == 0) consecutivePeriods = "LAB".equals(subjectType) ? 3 : 1;
        if ("THEORY".equals(subjectType) && consecutivePeriods == 1) return consecutivePeriods;
        if ("LAB".equals(subjectType) && (consecutivePeriods == 2 || consecutivePeriods == 3)) return consecutivePeriods;
        throw new IllegalArgumentException("Theory subjects use one period; lab subjects must use a two- or three-period block.");
    }

    public record FacultyRequest(@NotBlank String facultyCode, @NotBlank String displayName,String email,String phone,String designation,String specialization) { }
    public record SubjectRequest(@NotBlank String subjectCode, @NotBlank String name,String shortName, @Positive int yearNo,
                                 @NotBlank String subjectType,int requiredConsecutivePeriods,String requiredRoomType) { }
    public record DivisionRequest(@Positive int yearNo, @NotBlank String divisionCode, @Positive int strength) { }
    public record RoomRequest(@NotBlank String roomCode, @NotBlank String name, @NotBlank String roomType,
                              @Positive int capacity,String building,String equipment) { }
    public record ActiveRequest(boolean active) { }
    public record DirectoryUpdate(String code,String name,int yearNo,String type,int capacity,String email,String phone,String designation,String specialization,String shortName,int requiredConsecutivePeriods,String requiredRoomType,String building,String equipment) { }
}
