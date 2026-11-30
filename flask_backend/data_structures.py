"""
data_structures.py — Core Python Data Structures for CourseHub

Demonstrates:
1. List        -> Course catalog storage & iteration
2. Dictionary  -> O(1) lookup tables for student and course records
3. Set         -> O(1) duplicate enrollment prevention
4. Queue       -> FIFO waiting list using collections.deque
5. Stack       -> LIFO recent registration activity
6. Algorithms  -> Linear Search, Binary Search, Quick Sort, and Merge Sort
"""

from collections import deque
from dataclasses import dataclass
from typing import Dict, List, Optional, Set, Tuple


@dataclass
class WaitlistNode:
    student_id: int
    student_name: str
    course_id: int
    course_code: str


class CourseCatalogDS:
    """In-memory data structures synchronized with SQLite records."""

    def __init__(self) -> None:
        self.course_list: List[dict] = []                 # List
        self.course_dict: Dict[int, dict] = {}            # Dictionary
        self.student_dict: Dict[int, dict] = {}           # Dictionary
        self.enrolled_set: Set[Tuple[int, int]] = set()   # Set
        self.waitlist_queues: Dict[int, deque] = {}       # Queue (FIFO)
        self.activity_stack: List[dict] = []              # Stack (LIFO)

    def sync(
        self,
        courses: List[dict],
        students: List[dict],
        enrollments: List[dict],
        activities: List[dict],
    ) -> None:
        self.course_list = list(courses)
        self.course_dict = {c["id"]: c for c in courses}
        self.student_dict = {s["id"]: s for s in students}
        self.enrolled_set = {
            (e["student_id"], e["course_id"])
            for e in enrollments
            if e["status"] in ("ENROLLED", "WAITLISTED")
        }

        self.waitlist_queues = {}
        waitlisted = sorted(
            [e for e in enrollments if e["status"] == "WAITLISTED"],
            key=lambda x: (x["waitlist_position"] or 999999, x["enrolled_at"]),
        )
        for item in waitlisted:
            cid = item["course_id"]
            if cid not in self.waitlist_queues:
                self.waitlist_queues[cid] = deque()
            student = self.student_dict.get(item["student_id"], {})
            course = self.course_dict.get(cid, {})
            self.waitlist_queues[cid].append(
                WaitlistNode(
                    student_id=item["student_id"],
                    student_name=student.get("full_name", f"Student #{item['student_id']}"),
                    course_id=cid,
                    course_code=course.get("code", "COURSE"),
                )
            )

        # Push oldest -> newest so pop() / [-1] is the top of the Stack
        self.activity_stack = list(reversed(activities))

    def has_duplicate(self, student_id: int, course_id: int) -> bool:
        return (student_id, course_id) in self.enrolled_set


def linear_search_courses(courses: List[dict], query: str) -> Tuple[List[dict], int]:
    """Linear Search O(n) across course title, code, instructor, and category."""
    q = query.strip().lower()
    if not q:
        return list(courses), 0
    matches: List[dict] = []
    comparisons = 0
    for course in courses:
        comparisons += 1
        haystack = " ".join(
            [
                course.get("code", ""),
                course.get("title", ""),
                course.get("instructor", ""),
                course.get("category", ""),
            ]
        ).lower()
        if q in haystack:
            matches.append(course)
    return matches, comparisons


def binary_search_by_code(courses: List[dict], target_code: str) -> Tuple[Optional[dict], int, List[str]]:
    """Binary Search O(log n) on a course list sorted by course code."""
    clean = target_code.strip().upper()
    if not clean or not courses:
        return None, 0, []
    sorted_courses = merge_sort_courses(courses, key="code")
    low, high = 0, len(sorted_courses) - 1
    comparisons = 0
    trace: List[str] = []

    while low <= high:
        mid = (low + high) // 2
        mid_code = sorted_courses[mid]["code"].upper()
        comparisons += 1
        trace.append(f"low={low}, high={high}, mid={mid} -> {mid_code}")
        if mid_code == clean:
            return sorted_courses[mid], comparisons, trace
        if mid_code < clean:
            low = mid + 1
        else:
            high = mid - 1
    return None, comparisons, trace


def quick_sort_courses(courses: List[dict], key: str = "title", reverse: bool = False) -> List[dict]:
    """Quick Sort O(n log n) average."""
    if len(courses) <= 1:
        return list(courses)
    pivot = courses[len(courses) // 2]
    pivot_val = _sort_value(pivot, key)
    left = [c for c in courses if (_sort_value(c, key) > pivot_val if reverse else _sort_value(c, key) < pivot_val)]
    middle = [c for c in courses if _sort_value(c, key) == pivot_val]
    right = [c for c in courses if (_sort_value(c, key) < pivot_val if reverse else _sort_value(c, key) > pivot_val)]
    return quick_sort_courses(left, key, reverse) + middle + quick_sort_courses(right, key, reverse)


def merge_sort_courses(courses: List[dict], key: str = "title", reverse: bool = False) -> List[dict]:
    """Merge Sort O(n log n) guaranteed stable sort."""
    if len(courses) <= 1:
        return list(courses)
    mid = len(courses) // 2
    left = merge_sort_courses(courses[:mid], key, reverse)
    right = merge_sort_courses(courses[mid:], key, reverse)
    return _merge(left, right, key, reverse)


def _merge(left: List[dict], right: List[dict], key: str, reverse: bool) -> List[dict]:
    merged: List[dict] = []
    i = j = 0
    while i < len(left) and j < len(right):
        lv = _sort_value(left[i], key)
        rv = _sort_value(right[j], key)
        take_left = lv >= rv if reverse else lv <= rv
        if take_left:
            merged.append(left[i])
            i += 1
        else:
            merged.append(right[j])
            j += 1
    merged.extend(left[i:])
    merged.extend(right[j:])
    return merged


def _sort_value(course: dict, key: str):
    if key == "fee":
        return float(course.get("fee", 0))
    if key == "seats":
        return int(course.get("capacity", 0)) - int(course.get("enrolled_count", 0))
    if key == "code":
        return str(course.get("code", "")).upper()
    return str(course.get("title", "")).lower()
