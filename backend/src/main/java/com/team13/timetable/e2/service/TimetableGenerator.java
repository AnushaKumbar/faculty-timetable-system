package com.team13.timetable.e2.service;

import com.team13.timetable.common.dto.ConstraintSnapshot;
import com.team13.timetable.common.dto.GenerationResult;
import com.team13.timetable.common.dto.RoomTypeDto;
import com.team13.timetable.common.dto.SubjectTypeDto;
import com.team13.timetable.common.dto.TimetableEntryDto;
import com.team13.timetable.e3.domain.SessionBlockPolicy;
import com.team13.timetable.e3.domain.SubjectKind;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** Pure Java constraint solver: it receives an immutable snapshot and never calls the database. */
public final class TimetableGenerator {

    public GenerationResult generate(ConstraintSnapshot snapshot) {
        if (snapshot == null) {
            throw new IllegalArgumentException("Constraint snapshot is required.");
        }
        long startedAt = System.nanoTime();
        long totalBudget = snapshot.generationTimeoutSeconds() * 1_000_000_000L;
        long totalDeadline = startedAt + totalBudget;
        Metrics metrics = new Metrics();

        BuildResult built;
        try {
            built = buildProblem(snapshot, totalDeadline);
        } catch (SearchDeadlineExpired ignored) {
            return result(snapshot, GenerationResult.Outcome.TIMED_OUT, List.of(), 0, 0, 0,
                    0, metrics, elapsedMillis(startedAt), List.of("Input preparation exceeded the generation time limit."));
        }
        if (!built.blockers().isEmpty()) {
            return result(snapshot, GenerationResult.Outcome.UNSATISFIABLE, List.of(), 0, 0, 0,
                    0, metrics, elapsedMillis(startedAt), built.blockers());
        }

        long firstTierBudget = totalBudget / 3;
        long secondTierBudget = totalBudget / 3;
        long[] tierBudgets = {firstTierBudget, secondTierBudget, totalBudget - firstTierBudget - secondTierBudget};
        long cumulativeBudget = 0;
        int lastTier = snapshot.workloadVarianceTarget() == null ? 2 : 3;

        for (int tier = 1; tier <= lastTier; tier++) {
            cumulativeBudget += tierBudgets[tier - 1];
            if (tier == lastTier && lastTier == 2) cumulativeBudget = totalBudget;
            long tierDeadline = Math.min(totalDeadline, startedAt + cumulativeBudget);
            StageSearch search = new StageSearch(built.problem(), tier, tierDeadline, totalDeadline, metrics);
            StageResult stageResult = search.run();
            if (stageResult.best() != null) {
                List<TimetableEntryDto> entries = stageResult.best().assignments().values().stream()
                        .flatMap(assignment -> assignment.toDtos().stream())
                        .sorted(Comparator.comparingLong(TimetableEntryDto::divisionId)
                                .thenComparingLong(TimetableEntryDto::subjectId)
                                .thenComparingInt(TimetableEntryDto::dayNo)
                                .thenComparingInt(TimetableEntryDto::periodNo))
                        .toList();
                return result(snapshot, GenerationResult.Outcome.FEASIBLE, entries,
                        stageResult.best().score(), stageResult.best().preferenceMatches(),
                        stageResult.best().workloadVariance(), tier, metrics, elapsedMillis(startedAt),
                        relaxationDescription(tier));
            }
            if (System.nanoTime() >= totalDeadline) {
                break;
            }
            // An exhaustive failed tier can move directly to the next relaxation tier.
            // A tier deadline is also an intentional limit; hard constraints remain in the domains.
        }

        boolean timedOut = System.nanoTime() >= totalDeadline;
        List<String> blockers = timedOut
                ? List.of("No feasible solution was found within the configured generation time limit.")
                : List.of("No assignment satisfies the hard constraints in any relaxation tier.");
        return result(snapshot, timedOut ? GenerationResult.Outcome.TIMED_OUT : GenerationResult.Outcome.UNSATISFIABLE,
                List.of(), 0, 0, 0, 3, metrics, elapsedMillis(startedAt), blockers);
    }

    private static BuildResult buildProblem(ConstraintSnapshot snapshot, long totalDeadline) {
        List<String> blockers = new ArrayList<>();
        if (snapshot.allocations().isEmpty()) {
            return new BuildResult(null, List.of("No HOD-configured division-subject allocations exist for this year."), 0);
        }

        Map<Long, ConstraintSnapshot.FacultyInput> facultyById = new LinkedHashMap<>();
        for (ConstraintSnapshot.FacultyInput faculty : snapshot.faculty()) {
            if (faculty.active()) facultyById.put(faculty.id(), faculty);
        }
        Map<Long, ConstraintSnapshot.SubjectInput> subjectsById = indexSubjects(snapshot);
        Map<Long, ConstraintSnapshot.DivisionInput> divisionsById = indexDivisions(snapshot);
        List<ConstraintSnapshot.RoomInput> rooms = snapshot.rooms();
        int totalSlots = snapshot.workingDays() * snapshot.periodsPerDay();
        Set<ConstraintSnapshot.FacultyAvailabilityInput> unavailable = new HashSet<>();
        Set<ConstraintSnapshot.FacultyAvailabilityInput> preferred = new HashSet<>();
        for (ConstraintSnapshot.FacultyAvailabilityInput slot : snapshot.facultyAvailability()) {
            if (slot.dayNo() > snapshot.workingDays() || slot.periodNo() > snapshot.periodsPerDay()) {
                blockers.add("Faculty availability contains a slot outside the configured calendar.");
            } else if (slot.preferred()) {
                preferred.add(slot);
            } else {
                unavailable.add(slot);
            }
        }
        if (!blockers.isEmpty()) return new BuildResult(null, List.copyOf(blockers), System.nanoTime() - (totalDeadline - snapshot.generationTimeoutSeconds() * 1_000_000_000L));

        Map<Long, BitSet> facultyOccupancy = new HashMap<>();
        Map<Long, BitSet> roomOccupancy = new HashMap<>();
        Map<Long, Integer> facultyLoads = new HashMap<>();
        facultyById.keySet().forEach(id -> facultyLoads.put(id, 0));
        int fixedRoomSlots = 0;
        int fixedLabSlots = 0;
        for (TimetableEntryDto fixed : snapshot.earlierYearEntries()) {
            checkDeadline(totalDeadline);
            if (fixed.yearNo() >= snapshot.targetYear()) {
                blockers.add("Generation snapshot included a non-earlier timetable year: " + fixed.yearNo() + ".");
                continue;
            }
            if (fixed.dayNo() > snapshot.workingDays() || fixed.periodNo() > snapshot.periodsPerDay()) {
                blockers.add("Earlier-year entry lies outside the configured calendar.");
                continue;
            }
            ConstraintSnapshot.FacultyInput faculty = facultyById.get(fixed.facultyId());
            if (faculty == null) {
                blockers.add("Earlier-year entry uses an inactive or unknown faculty member " + fixed.facultyCode() + ".");
            }
            int slot = slotIndex(fixed.dayNo(), fixed.periodNo(), snapshot.periodsPerDay());
            BitSet facultyBits = facultyOccupancy.computeIfAbsent(fixed.facultyId(), ignored -> new BitSet(totalSlots));
            if (facultyBits.get(slot)) {
                blockers.add("Earlier submitted years already double-book faculty " + fixed.facultyCode()
                        + " on day " + fixed.dayNo() + " period " + fixed.periodNo() + ".");
            }
            facultyBits.set(slot);
            BitSet roomBits = roomOccupancy.computeIfAbsent(fixed.roomId(), ignored -> new BitSet(totalSlots));
            if (roomBits.get(slot)) {
                blockers.add("Earlier submitted years already double-book room " + fixed.roomCode()
                        + " on day " + fixed.dayNo() + " period " + fixed.periodNo() + ".");
            }
            roomBits.set(slot);
            fixedRoomSlots++;
            if (fixed.roomType() == RoomTypeDto.LAB) fixedLabSlots++;
            if (faculty != null) facultyLoads.merge(faculty.id(), 1, Integer::sum);
        }
        for (Map.Entry<Long, Integer> load : facultyLoads.entrySet()) {
            ConstraintSnapshot.FacultyInput faculty = facultyById.get(load.getKey());
            if (load.getValue() > faculty.maxWeeklyHours()) {
                blockers.add("Earlier submitted years already exceed " + faculty.code() + "'s maximum weekly workload.");
            }
        }

        List<Session> sessions = new ArrayList<>();
        Map<GroupKey, List<Session>> sessionsByGroup = new LinkedHashMap<>();
        Map<GroupKey, List<Candidate>> candidatesByGroup = new LinkedHashMap<>();
        Set<GroupKey> seenAssignments = new HashSet<>();
        int requiredSessionCount = 0;
        int requiredLabCount = 0;
        for (ConstraintSnapshot.AllocationInput allocation : snapshot.allocations()) {
            checkDeadline(totalDeadline);
            ConstraintSnapshot.DivisionInput division = divisionsById.get(allocation.divisionId());
            ConstraintSnapshot.SubjectInput subject = subjectsById.get(allocation.subjectId());
            if (division == null || division.yearNo() != snapshot.targetYear()) {
                blockers.add("Allocation references a missing or wrong-year division " + allocation.divisionId() + ".");
                continue;
            }
            if (subject == null || subject.yearNo() != snapshot.targetYear()) {
                blockers.add("Allocation references a missing or wrong-year subject " + allocation.subjectId() + ".");
                continue;
            }
            GroupKey key = new GroupKey(division.id(), subject.id());
            if (!seenAssignments.add(key)) {
                blockers.add("Allocation repeats subject " + subject.code() + " for division " + division.code() + ".");
                continue;
            }
            int blockLength = subject.requiredConsecutivePeriods();
            if(allocation.weeklyHours()%blockLength!=0){blockers.add("Required weekly hours for "+subject.code()+" must be divisible by its "+blockLength+"-period consecutive block.");continue;}
            List<ConstraintSnapshot.FacultyInput> eligibleFaculty = facultyById.values().stream()
                    .filter(faculty -> snapshot.eligibility().contains(
                            new ConstraintSnapshot.EligibilityInput(faculty.id(), subject.id())))
                    .toList();
            if (eligibleFaculty.isEmpty()) {
                blockers.add("No active faculty member is eligible to teach " + subject.code() + ".");
            }
            List<ConstraintSnapshot.RoomInput> suitableRooms = rooms.stream()
                    .filter(room -> room.capacity() >= division.strength())
                    .filter(room -> room.type() == subject.requiredRoomType())
                    .toList();
            if (suitableRooms.isEmpty()) {
                blockers.add("No room with the required type and capacity is available for " + subject.code()
                        + " and division " + division.code() + ".");
            }
            List<Candidate> groupCandidates = new ArrayList<>();
            if (!eligibleFaculty.isEmpty() && !suitableRooms.isEmpty()) {
                for (ConstraintSnapshot.FacultyInput faculty : eligibleFaculty) {
                    for (ConstraintSnapshot.RoomInput room : suitableRooms) {
                        for (int day = 1; day <= snapshot.workingDays(); day++) {
                            for (int period = 1; period <= snapshot.periodsPerDay()-blockLength+1; period++) {
                                checkDeadline(totalDeadline);
                                List<Integer> slots=new ArrayList<>();boolean legal=true,allPreferred=true;
                                for(int offset=0;offset<blockLength;offset++){
                                    int currentPeriod=period+offset;int slot=slotIndex(day,currentPeriod,snapshot.periodsPerDay());slots.add(slot);
                                    if(snapshot.nonTeachingSlots().contains(new ConstraintSnapshot.SlotInput(day,currentPeriod))
                                            ||unavailable.contains(new ConstraintSnapshot.FacultyAvailabilityInput(faculty.id(),day,currentPeriod,false))
                                            ||facultyOccupancy.getOrDefault(faculty.id(),new BitSet()).get(slot)
                                            ||roomOccupancy.getOrDefault(room.id(),new BitSet()).get(slot)){legal=false;break;}
                                    allPreferred &= preferred.contains(new ConstraintSnapshot.FacultyAvailabilityInput(faculty.id(),day,currentPeriod,true));
                                }
                                if(legal)groupCandidates.add(new Candidate(faculty,room,day,period,slots,allPreferred));
                            }
                        }
                    }
                }
            }
            if (groupCandidates.isEmpty()) {
                blockers.add("No legal faculty-room-slot candidate remains for " + subject.code()
                        + " and division " + division.code() + " after calendar and earlier-year restrictions.");
            }
            candidatesByGroup.put(key, List.copyOf(groupCandidates));
            List<Session> siblings = new ArrayList<>();
            for (int ordinal = 1; ordinal <= allocation.weeklyHours()/blockLength; ordinal++) {
                Session session = new Session(key, ordinal, division, subject, allocation.weeklyHours());
                sessions.add(session);
                siblings.add(session);
            }
            sessionsByGroup.put(key, siblings);
            requiredSessionCount += allocation.weeklyHours();
            if (subject.type() == SubjectTypeDto.LAB) requiredLabCount += allocation.weeklyHours();
        }

        if (!blockers.isEmpty()) return new BuildResult(null, List.copyOf(blockers), 0);
        if (sessions.isEmpty()) return new BuildResult(null, List.of("No required teaching sessions were configured."), 0);
        int availableRoomSlots = rooms.size() * totalSlots - fixedRoomSlots;
        if (requiredSessionCount > availableRoomSlots) {
            return new BuildResult(null, List.of("Required sessions " + requiredSessionCount
                    + " exceed available room-periods " + availableRoomSlots + "."), 0);
        }
        long remainingFacultyCapacity = facultyById.values().stream()
                .mapToLong(faculty -> Math.max(0, faculty.maxWeeklyHours() - facultyLoads.getOrDefault(faculty.id(), 0)))
                .sum();
        if (requiredSessionCount > remainingFacultyCapacity) {
            return new BuildResult(null, List.of("Required sessions exceed the remaining active faculty-hour capacity."), 0);
        }
        long availableLabRoomSlots = rooms.stream().filter(room -> room.type() == RoomTypeDto.LAB)
                .mapToLong(room -> Math.max(0, totalSlots - roomOccupancy.getOrDefault(room.id(), new BitSet()).cardinality()))
                .sum();
        if (requiredLabCount > availableLabRoomSlots) {
            return new BuildResult(null, List.of("Required lab sessions " + requiredLabCount
                    + " exceed remaining lab-room periods " + availableLabRoomSlots + "."), 0);
        }

        Problem problem = new Problem(snapshot, sessions, sessionsByGroup, candidatesByGroup,
                facultyById, facultyOccupancy, roomOccupancy, facultyLoads, preferred);
        return new BuildResult(problem, List.of(), 0);
    }

    private static Map<Long, ConstraintSnapshot.SubjectInput> indexSubjects(ConstraintSnapshot snapshot) {
        Map<Long, ConstraintSnapshot.SubjectInput> result = new LinkedHashMap<>();
        snapshot.subjects().forEach(subject -> result.put(subject.id(), subject));
        return result;
    }

    private static Map<Long, ConstraintSnapshot.DivisionInput> indexDivisions(ConstraintSnapshot snapshot) {
        Map<Long, ConstraintSnapshot.DivisionInput> result = new LinkedHashMap<>();
        snapshot.divisions().forEach(division -> result.put(division.id(), division));
        return result;
    }

    private static int slotIndex(int dayNo, int periodNo, int periodsPerDay) {
        return (dayNo - 1) * periodsPerDay + periodNo - 1;
    }

    private static void checkDeadline(long deadline) {
        if (System.nanoTime() >= deadline) throw new SearchDeadlineExpired();
    }

    private static long elapsedMillis(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000L;
    }

    private static List<String> relaxationDescription(int tier) {
        return switch (tier) {
            case 1 -> List.of();
            case 2 -> List.of("Faculty preferences");
            default -> List.of("Faculty preferences", "Workload-balance target");
        };
    }

    private static GenerationResult result(ConstraintSnapshot snapshot, GenerationResult.Outcome outcome,
                                           List<TimetableEntryDto> entries, double score, int preferenceMatches,
                                           double variance, int tier, Metrics metrics, long elapsedMillis,
                                           List<String> blockers) {
        return new GenerationResult(outcome, entries, snapshot.allocationVersionId(), snapshot.allocationFingerprint(),
                snapshot.sourceYears(), score, preferenceMatches, variance, tier,
                outcome == GenerationResult.Outcome.FEASIBLE ? relaxationDescription(tier) : List.of(),
                metrics.nodes, metrics.backtracks, elapsedMillis, blockers);
    }

    private static final class StageSearch {
        private final Problem problem;
        private final int tier;
        private final long tierDeadline;
        private final long totalDeadline;
        private final Metrics metrics;
        private final Map<Session, Assignment> assigned = new LinkedHashMap<>();
        private final Map<GroupKey, Long> facultyByGroup = new HashMap<>();
        private final Map<GroupKey, Map<Integer, Assignment>> assignmentsByGroup = new HashMap<>();
        private Best best;
        private boolean exhaustive = true;

        private StageSearch(Problem problem, int tier, long tierDeadline, long totalDeadline, Metrics metrics) {
            this.problem = problem;
            this.tier = tier;
            this.tierDeadline = tierDeadline;
            this.totalDeadline = totalDeadline;
            this.metrics = metrics;
            problem.groups().keySet().forEach(key -> assignmentsByGroup.put(key, new HashMap<>()));
        }

        private StageResult run() {
            if (tier == 1 && problem.sessions().stream().anyMatch(session -> problem.candidates(session).stream()
                    .noneMatch(Candidate::preferred))) {
                return new StageResult(null, true);
            }
            search();
            return new StageResult(best, exhaustive);
        }

        private void search() {
            if (deadlineReached()) {
                exhaustive = false;
                metrics.tierTimedOut = true;
                return;
            }
            metrics.nodes++;
            if (assigned.size() == problem.sessions().size()) {
                considerCompleteAssignment();
                return;
            }

            Session selected = null;
            List<Candidate> selectedDomain = List.of();
            int bestDegree = Integer.MIN_VALUE;
            for (Session session : problem.sessions()) {
                if (assigned.containsKey(session)) continue;
                List<Candidate> domain = validCandidates(session);
                if (domain.isEmpty()) {
                    metrics.backtracks++;
                    return;
                }
                int degree = problem.degree(session);
                if (selected == null || domain.size() < selectedDomain.size()
                        || (domain.size() == selectedDomain.size() && degree > bestDegree)) {
                    selected = session;
                    selectedDomain = domain;
                    bestDegree = degree;
                }
            }

            for (Candidate candidate : selectedDomain) {
                if (deadlineReached()) {
                    exhaustive = false;
                    metrics.tierTimedOut = true;
                    return;
                }
                place(selected, candidate);
                // Re-evaluating every unassigned domain is forward checking and MRV selection.
                search();
                remove(selected, candidate);
                if (!exhaustive && deadlineReached()) return;
            }
        }

        private List<Candidate> validCandidates(Session session) {
            Long boundFaculty = facultyByGroup.get(session.group());
            List<Candidate> result = new ArrayList<>();
            for (Candidate candidate : problem.candidates(session)) {
                if (boundFaculty != null && candidate.faculty().id() != boundFaculty) continue;
                if (tier == 1 && !candidate.preferred()) continue;
                if (session.subject().type() == SubjectTypeDto.THEORY && candidate.duration() != 1) continue;
                if (problem.facultyLoads().getOrDefault(candidate.faculty().id(), 0) + candidate.duration()
                        > candidate.faculty().maxWeeklyHours()) continue;
                if (candidate.slotIndexes().stream().anyMatch(slot->isOccupied(problem.facultyOccupancy(),candidate.faculty().id(),slot)
                        ||isOccupied(problem.roomOccupancy(),candidate.room().id(),slot)
                        ||isOccupied(problem.divisionOccupancy(),session.division().id(),slot))) continue;
                boolean adjacentTheory = session.subject().type() == SubjectTypeDto.THEORY
                        && assignmentsByGroup.get(session.group()).values().stream()
                                .map(Assignment::candidate)
                                .anyMatch(existing -> SessionBlockPolicy.consecutiveSessionsConflict(SubjectKind.THEORY,
                                        candidate.dayNo(), candidate.periodNo(), candidate.duration(),
                                        existing.dayNo(), existing.periodNo(), existing.duration()));
                if (adjacentTheory) continue;
                if (!respectsSymmetry(session, candidate)) continue;
                result.add(candidate);
            }
            Map<Candidate, Long> randomTieBreak = new HashMap<>();
            result.forEach(candidate -> randomTieBreak.put(candidate, ThreadLocalRandom.current().nextLong()));
            result.sort(Comparator
                    .comparing(Candidate::preferred).reversed()
                    .thenComparingInt(candidate -> problem.facultyLoads().getOrDefault(candidate.faculty().id(), 0))
                    .thenComparingLong(randomTieBreak::get));
            return result;
        }

        private boolean respectsSymmetry(Session session, Candidate candidate) {
            Map<Integer, Assignment> siblingAssignments = assignmentsByGroup.get(session.group());
            for (Map.Entry<Integer, Assignment> sibling : siblingAssignments.entrySet()) {
                int siblingSlot = sibling.getValue().candidate().slotIndex();
                if (sibling.getKey() < session.ordinal() && siblingSlot >= candidate.slotIndex()) return false;
                if (sibling.getKey() > session.ordinal() && candidate.slotIndex() >= siblingSlot) return false;
            }
            return true;
        }

        private void place(Session session, Candidate candidate) {
            assigned.put(session, new Assignment(session, candidate));
            assignmentsByGroup.get(session.group()).put(session.ordinal(), assigned.get(session));
            facultyByGroup.putIfAbsent(session.group(), candidate.faculty().id());
            for(int slot:candidate.slotIndexes()){
                mark(problem.facultyOccupancy(), candidate.faculty().id(), slot);
                mark(problem.roomOccupancy(), candidate.room().id(), slot);
                mark(problem.divisionOccupancy(), session.division().id(), slot);
            }
            problem.facultyLoads().merge(candidate.faculty().id(), candidate.duration(), Integer::sum);
        }

        private void remove(Session session, Candidate candidate) {
            assigned.remove(session);
            assignmentsByGroup.get(session.group()).remove(session.ordinal());
            if (assignmentsByGroup.get(session.group()).isEmpty()) facultyByGroup.remove(session.group());
            for(int slot:candidate.slotIndexes()){
                unmark(problem.facultyOccupancy(), candidate.faculty().id(), slot);
                unmark(problem.roomOccupancy(), candidate.room().id(), slot);
                unmark(problem.divisionOccupancy(), session.division().id(), slot);
            }
            problem.facultyLoads().merge(candidate.faculty().id(), -candidate.duration(), Integer::sum);
        }

        private void considerCompleteAssignment() {
            double variance = workloadVariance(problem.facultyLoads(), problem.facultyById().values());
            Double target = problem.snapshot().workloadVarianceTarget();
            boolean balanceRelaxed = tier == 3;
            if (!balanceRelaxed && target != null && variance > target) return;
            int preferenceMatches = (int) assigned.values().stream()
                    .filter(assignment -> assignment.candidate().preferred()).count();
            double score = 2.0 * preferenceMatches - variance;
            if (best == null || score > best.score()
                    || (score == best.score() && variance < best.workloadVariance())) {
                best = new Best(Map.copyOf(assigned), score, preferenceMatches, variance);
            }
        }

        private boolean deadlineReached() {
            long now = System.nanoTime();
            if (now >= totalDeadline) return true;
            return now >= tierDeadline;
        }
    }

    private static boolean isOccupied(Map<Long, BitSet> occupancy, long resourceId, int slot) {
        BitSet bits = occupancy.get(resourceId);
        return bits != null && bits.get(slot);
    }

    private static void mark(Map<Long, BitSet> occupancy, long resourceId, int slot) {
        occupancy.computeIfAbsent(resourceId, ignored -> new BitSet()).set(slot);
    }

    private static void unmark(Map<Long, BitSet> occupancy, long resourceId, int slot) {
        BitSet bits = occupancy.get(resourceId);
        if (bits != null) bits.clear(slot);
    }

    private static double workloadVariance(Map<Long, Integer> workloads,
                                          java.util.Collection<ConstraintSnapshot.FacultyInput> faculty) {
        if (faculty.isEmpty()) return 0.0;
        double mean = faculty.stream().mapToInt(member -> workloads.getOrDefault(member.id(), 0)).average().orElse(0.0);
        return faculty.stream().mapToDouble(member -> {
            double difference = workloads.getOrDefault(member.id(), 0) - mean;
            return difference * difference;
        }).average().orElse(0.0);
    }

    private static final class Problem {
        private final ConstraintSnapshot snapshot;
        private final List<Session> sessions;
        private final Map<GroupKey, List<Session>> groups;
        private final Map<GroupKey, List<Candidate>> candidates;
        private final Map<Long, ConstraintSnapshot.FacultyInput> facultyById;
        private final Map<Long, BitSet> facultyOccupancy;
        private final Map<Long, BitSet> roomOccupancy;
        private final Map<Long, BitSet> divisionOccupancy = new HashMap<>();
        private final Map<Long, Integer> facultyLoads;
        private final Map<Session, Integer> degrees;

        private Problem(ConstraintSnapshot snapshot, List<Session> sessions, Map<GroupKey, List<Session>> groups,
                        Map<GroupKey, List<Candidate>> candidates,
                        Map<Long, ConstraintSnapshot.FacultyInput> facultyById,
                        Map<Long, BitSet> facultyOccupancy, Map<Long, BitSet> roomOccupancy,
                        Map<Long, Integer> facultyLoads, Set<ConstraintSnapshot.FacultyAvailabilityInput> preferred) {
            this.snapshot = snapshot;
            this.sessions = List.copyOf(sessions);
            this.groups = groups;
            this.candidates = candidates;
            this.facultyById = facultyById;
            this.facultyOccupancy = facultyOccupancy;
            this.roomOccupancy = roomOccupancy;
            this.facultyLoads = facultyLoads;
            this.degrees = calculateDegrees(sessions, candidates);
        }

        private Map<Session, Integer> calculateDegrees(List<Session> variables, Map<GroupKey, List<Candidate>> domains) {
            Map<Session, Integer> degreeBySession = new HashMap<>();
            for (Session left : variables) {
                Set<Long> leftFaculty = new HashSet<>();
                Set<Long> leftRooms = new HashSet<>();
                for (Candidate candidate : domains.getOrDefault(left.group(), List.of())) {
                    leftFaculty.add(candidate.faculty().id());
                    leftRooms.add(candidate.room().id());
                }
                int degree = 0;
                for (Session right : variables) {
                    if (left == right) continue;
                    if (left.group().equals(right.group()) || intersects(leftFaculty, right, domains, true)
                            || intersects(leftRooms, right, domains, false)) {
                        degree++;
                    }
                }
                degreeBySession.put(left, degree);
            }
            return degreeBySession;
        }

        private static boolean intersects(Set<Long> resources, Session session,
                                          Map<GroupKey, List<Candidate>> domains, boolean faculty) {
            for (Candidate candidate : domains.getOrDefault(session.group(), List.of())) {
                if (resources.contains(faculty ? candidate.faculty().id() : candidate.room().id())) return true;
            }
            return false;
        }

        private int degree(Session session) { return degrees.getOrDefault(session, 0); }
        private ConstraintSnapshot snapshot() { return snapshot; }
        private List<Session> sessions() { return sessions; }
        private Map<GroupKey, List<Session>> groups() { return groups; }
        private List<Candidate> candidates(Session session) { return candidates.getOrDefault(session.group(), List.of()); }
        private Map<Long, ConstraintSnapshot.FacultyInput> facultyById() { return facultyById; }
        private Map<Long, BitSet> facultyOccupancy() { return facultyOccupancy; }
        private Map<Long, BitSet> roomOccupancy() { return roomOccupancy; }
        private Map<Long, BitSet> divisionOccupancy() { return divisionOccupancy; }
        private Map<Long, Integer> facultyLoads() { return facultyLoads; }
    }

    private record GroupKey(long divisionId, long subjectId) {
    }

    private record Session(GroupKey group, int ordinal, ConstraintSnapshot.DivisionInput division,
                           ConstraintSnapshot.SubjectInput subject, int weeklyHours) {
    }

    private record Candidate(ConstraintSnapshot.FacultyInput faculty, ConstraintSnapshot.RoomInput room,
                             int dayNo, int periodNo, List<Integer> slotIndexes, boolean preferred) {
        private Candidate { slotIndexes=List.copyOf(slotIndexes); }
        private int slotIndex(){return slotIndexes.getFirst();}
        private int duration(){return slotIndexes.size();}
    }

    private record Assignment(Session session, Candidate candidate) {
        private List<TimetableEntryDto> toDtos() {
            List<TimetableEntryDto> entries=new ArrayList<>();
            int blockLength = session.subject().requiredConsecutivePeriods();
            for(int offset=0;offset<candidate.duration();offset++)entries.add(new TimetableEntryDto(0, session.subject().yearNo(), session.division().id(), session.division().code(),
                    session.division().strength(), session.subject().id(), session.subject().code(), session.subject().type(),
                    candidate.faculty().id(), candidate.faculty().code(), candidate.faculty().maxWeeklyHours(),
                    candidate.room().id(), candidate.room().code(), candidate.room().type(), candidate.room().capacity(),
                    candidate.dayNo(), candidate.periodNo()+offset,session.subject().requiredRoomType(),blockLength));
            return List.copyOf(entries);
        }
    }

    private record Best(Map<Session, Assignment> assignments, double score, int preferenceMatches,
                        double workloadVariance) {
    }

    private record StageResult(Best best, boolean exhaustive) {
    }

    private record BuildResult(Problem problem, List<String> blockers, long preparationNanos) {
    }

    private static final class Metrics {
        private long nodes;
        private long backtracks;
        private boolean tierTimedOut;
    }

    private static final class SearchDeadlineExpired extends RuntimeException {
    }
}
