package com.team13.timetable.e2.service;

import com.team13.timetable.common.dto.ConstraintSnapshot;
import com.team13.timetable.common.dto.GenerationResult;
import com.team13.timetable.common.dto.RoomTypeDto;
import com.team13.timetable.common.dto.SubjectTypeDto;
import com.team13.timetable.common.dto.TimetableEntryDto;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TC15: three complete sequential pilot generations for each year, measured by the real CSP solver. */
class PilotGenerationPerformanceTest {
    private final TimetableGenerator generator = new TimetableGenerator();

    @Test
    void pilotCatalogCompletesThreeSequentialRunsPerYearWithinFiveMinutes() {
        long[][] durations = new long[3][4];
        for (int trial=0; trial<3; trial++) {
            List<TimetableEntryDto> earlierEntries = new ArrayList<>();
            List<ConstraintSnapshot.SourceYearInput> sourceYears = new ArrayList<>();
            for (int year=1; year<=4; year++) {
                ConstraintSnapshot snapshot = pilotSnapshot(year, earlierEntries, sourceYears);
                GenerationResult result = generator.generate(snapshot);
                durations[trial][year-1] = result.elapsedMillis();
                assertEquals(GenerationResult.Outcome.FEASIBLE, result.outcome(),
                        "Trial " + (trial+1) + ", Year " + year + ": " + result.blockingConstraints());
                assertTrue(result.elapsedMillis() <= 300_000,
                        "Trial " + (trial+1) + ", Year " + year + " exceeded NFR-01.");
                earlierEntries.addAll(result.entries());
                if (year < 4) sourceYears.add(new ConstraintSnapshot.SourceYearInput(year, trial * 4L + year,
                        "pilot-trial-" + trial + "-year-" + year));
            }
        }
        for (int trial=0; trial<durations.length; trial++) {
            System.out.printf("TC15 trial %d (ms): Y1=%d Y2=%d Y3=%d Y4=%d%n", trial+1,
                    durations[trial][0], durations[trial][1], durations[trial][2], durations[trial][3]);
        }
    }

    private static ConstraintSnapshot pilotSnapshot(int year, List<TimetableEntryDto> earlier,
                                                     List<ConstraintSnapshot.SourceYearInput> sourceYears) {
        int[] yearStarts={1,9,17,24};
        int[] counts={8,8,7,7};
        List<ConstraintSnapshot.SubjectInput> subjects=new ArrayList<>();
        for(int y=1;y<=4;y++) for(int i=0;i<counts[y-1];i++) {
            int id=yearStarts[y-1]+i;
            subjects.add(new ConstraintSnapshot.SubjectInput(id,"PILOT-Y"+y+"-"+(i+1),y,SubjectTypeDto.THEORY));
        }
        long subjectId=yearStarts[year-1];
        Set<ConstraintSnapshot.EligibilityInput> eligibility=new HashSet<>();
        eligibility.add(new ConstraintSnapshot.EligibilityInput(year,subjectId));
        List<ConstraintSnapshot.FacultyInput> faculty=List.of(
                new ConstraintSnapshot.FacultyInput(1,"PILOT-F1",20,true),
                new ConstraintSnapshot.FacultyInput(2,"PILOT-F2",20,true),
                new ConstraintSnapshot.FacultyInput(3,"PILOT-F3",20,true),
                new ConstraintSnapshot.FacultyInput(4,"PILOT-F4",20,true));
        List<ConstraintSnapshot.RoomInput> rooms=new ArrayList<>();
        for(int id=1;id<=8;id++) rooms.add(new ConstraintSnapshot.RoomInput(id,"PILOT-R"+id,
                id<=5?RoomTypeDto.CLASSROOM:RoomTypeDto.LAB,60));
        return new ConstraintSnapshot(1,1,year,5,7,300,null,year,"pilot-allocation-v"+year,
                faculty,subjects,List.of(new ConstraintSnapshot.DivisionInput(year,year,"A",40)),rooms,
                List.of(new ConstraintSnapshot.AllocationInput(year,subjectId,3)),eligibility,
                Set.of(),Set.of(),earlier,sourceYears);
    }
}
