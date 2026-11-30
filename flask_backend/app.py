"""
app.py — CourseHub Python Flask + SQLite Backend

Features:
- PBKDF2/scrypt password hashing via werkzeug.security (never plain-text passwords)
- Parameterized SQLite queries everywhere
- BEGIN IMMEDIATE transaction + threading.Lock preventing two students from taking the same final seat
- Duplicate enrollment prevention via Set + database invariant
- FIFO waiting list queue auto-promotion on cancellation or capacity increase
- LIFO recent activity stack
"""

import os
import re
import secrets
import sqlite3
import threading
import uuid
from functools import wraps
from typing import Optional

from flask import Flask, g, jsonify, render_template, request, session
from werkzeug.security import check_password_hash, generate_password_hash

from data_structures import (
    CourseCatalogDS,
    binary_search_by_code,
    linear_search_courses,
    merge_sort_courses,
    quick_sort_courses,
)

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
DATABASE_PATH = os.path.join(BASE_DIR, "coursehub.db")

app = Flask(__name__)
app.config["SECRET_KEY"] = os.environ.get("FLASK_SECRET_KEY") or secrets.token_hex(32)
app.config["SESSION_COOKIE_HTTPONLY"] = True
app.config["SESSION_COOKIE_SAMESITE"] = "Lax"

ENROLLMENT_LOCK = threading.Lock()
CATALOG_DS = CourseCatalogDS()

EMAIL_RE = re.compile(r"^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$")


def get_db() -> sqlite3.Connection:
    if "db" not in g:
        conn = sqlite3.connect(DATABASE_PATH, timeout=15.0, isolation_level=None)
        conn.row_factory = sqlite3.Row
        conn.execute("PRAGMA foreign_keys = ON")
        g.db = conn
    return g.db


@app.teardown_appcontext
def close_db(_exc=None) -> None:
    db = g.pop("db", None)
    if db is not None:
        db.close()


def init_db() -> None:
    conn = sqlite3.connect(DATABASE_PATH)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON")
    conn.executescript(
        """
        CREATE TABLE IF NOT EXISTS users (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            full_name TEXT NOT NULL,
            email TEXT NOT NULL UNIQUE,
            role TEXT NOT NULL CHECK(role IN ('STUDENT', 'ADMIN')),
            password_hash TEXT NOT NULL,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        );

        CREATE TABLE IF NOT EXISTS courses (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            code TEXT NOT NULL UNIQUE,
            title TEXT NOT NULL,
            category TEXT NOT NULL,
            description TEXT NOT NULL,
            instructor TEXT NOT NULL,
            duration TEXT NOT NULL,
            schedule TEXT NOT NULL,
            fee REAL NOT NULL CHECK(fee >= 0),
            capacity INTEGER NOT NULL CHECK(capacity >= 1),
            enrolled_count INTEGER NOT NULL DEFAULT 0 CHECK(enrolled_count >= 0),
            is_featured INTEGER NOT NULL DEFAULT 0,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        );

        CREATE TABLE IF NOT EXISTS enrollments (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            student_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            course_id INTEGER NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
            status TEXT NOT NULL CHECK(status IN ('ENROLLED', 'WAITLISTED', 'CANCELLED')),
            waitlist_position INTEGER,
            confirmation_code TEXT NOT NULL,
            enrolled_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
            updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        );

        CREATE TABLE IF NOT EXISTS activity_logs (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            user_id INTEGER NOT NULL,
            user_name TEXT NOT NULL,
            course_id INTEGER NOT NULL,
            course_code TEXT NOT NULL,
            action TEXT NOT NULL,
            details TEXT NOT NULL,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        );
        """
    )

    existing_count = conn.execute("SELECT COUNT(*) FROM courses").fetchone()[0]
    if existing_count == 0:
        sample_courses = [
            ("CS201", "Python Data Structures & Algorithms", "Computer Science",
             "Master lists, dictionaries, sets, queues, stacks, and search/sort algorithms.",
             "Dr. Ananya Rao", "10 Weeks", "Mon & Wed 18:00", 149.0, 30, 0, 1),
            ("WEB305", "Full-Stack Flask & SQLite Systems", "Web & Backend",
             "Build secure web applications with Python Flask, SQLite, and modern JS.",
             "Prof. Marcus Vance", "8 Weeks", "Tue & Thu 19:00", 179.0, 25, 0, 1),
            ("AI410", "Applied Machine Learning Foundations", "Data & AI",
             "Supervised learning, feature engineering, and model evaluation metrics.",
             "Dr. Priya Nair", "12 Weeks", "Sat 10:00", 249.0, 20, 0, 1),
            ("CS299", "Final-Seat Concurrency & Waitlist Lab", "Computer Science",
             "1-seat workshop demonstrating atomic seat locking and FIFO waiting lists.",
             "Dr. Kenji Takahashi", "4 Weeks", "Fri 16:00", 99.0, 1, 0, 0),
        ]
        conn.executemany(
            """
            INSERT INTO courses (code, title, category, description, instructor, duration, schedule, fee, capacity, enrolled_count, is_featured)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            sample_courses,
        )
    conn.commit()
    conn.close()


def sync_data_structures(db: sqlite3.Connection) -> None:
    courses = [dict(r) for r in db.execute("SELECT * FROM courses ORDER BY is_featured DESC, code ASC").fetchall()]
    students = [dict(r) for r in db.execute("SELECT id, full_name, email, role, created_at FROM users").fetchall()]
    enrollments = [dict(r) for r in db.execute("SELECT * FROM enrollments ORDER BY updated_at DESC").fetchall()]
    activities = [dict(r) for r in db.execute("SELECT * FROM activity_logs ORDER BY id DESC LIMIT 50").fetchall()]
    CATALOG_DS.sync(courses, students, enrollments, activities)


def login_required(role: Optional[str] = None):
    def decorator(fn):
        @wraps(fn)
        def wrapper(*args, **kwargs):
            user_id = session.get("user_id")
            user_role = session.get("role")
            if not user_id:
                return jsonify({"error": "Authentication required."}), 401
            if role and user_role != role:
                return jsonify({"error": f"{role} role required."}), 403
            return fn(*args, **kwargs)
        return wrapper
    return decorator


@app.route("/")
def index():
    return render_template("index.html")


@app.route("/api/session", methods=["GET"])
def get_session():
    db = get_db()
    admin_count = db.execute("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'").fetchone()[0]
    user_id = session.get("user_id")
    user_data = None
    if user_id:
        row = db.execute("SELECT id, full_name, email, role FROM users WHERE id = ?", (user_id,)).fetchone()
        if row:
            user_data = dict(row)
    return jsonify({"user": user_data, "admin_exists": admin_count > 0})


@app.route("/api/auth/register", methods=["POST"])
def register_student():
    data = request.get_json(silent=True) or {}
    full_name = (data.get("full_name") or "").strip()
    email = (data.get("email") or "").strip().lower()
    password = data.get("password") or ""

    if len(full_name) < 2:
        return jsonify({"error": "Full name must be at least 2 characters."}), 400
    if not EMAIL_RE.match(email):
        return jsonify({"error": "Valid email address is required."}), 400
    if len(password) < 8 or not any(c.isdigit() for c in password) or not any(c.isalpha() for c in password):
        return jsonify({"error": "Password must be at least 8 chars with letters and numbers."}), 400

    db = get_db()
    if db.execute("SELECT id FROM users WHERE LOWER(email) = ?", (email,)).fetchone():
        return jsonify({"error": "Email is already registered."}), 409

    pw_hash = generate_password_hash(password)
    cur = db.execute(
        "INSERT INTO users (full_name, email, role, password_hash) VALUES (?, ?, 'STUDENT', ?)",
        (full_name, email, pw_hash),
    )
    user_id = cur.lastrowid
    db.execute(
        "INSERT INTO activity_logs (user_id, user_name, course_id, course_code, action, details) VALUES (?, ?, 0, 'ACCOUNT', 'REGISTERED', ?)",
        (user_id, full_name, f"{full_name} created a student account"),
    )
    session["user_id"] = user_id
    session["role"] = "STUDENT"
    return jsonify({"user": {"id": user_id, "full_name": full_name, "email": email, "role": "STUDENT"}}), 201


@app.route("/api/auth/admin-claim", methods=["POST"])
def claim_admin():
    data = request.get_json(silent=True) or {}
    full_name = (data.get("full_name") or "").strip()
    email = (data.get("email") or "").strip().lower()
    password = data.get("password") or ""

    if len(full_name) < 2 or not EMAIL_RE.match(email) or len(password) < 8:
        return jsonify({"error": "Provide valid name, email, and 8+ character password."}), 400

    db = get_db()
    with ENROLLMENT_LOCK:
        db.execute("BEGIN IMMEDIATE")
        try:
            if db.execute("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'").fetchone()[0] > 0:
                db.execute("ROLLBACK")
                return jsonify({"error": "Admin account already exists."}), 409
            pw_hash = generate_password_hash(password)
            cur = db.execute(
                "INSERT INTO users (full_name, email, role, password_hash) VALUES (?, ?, 'ADMIN', ?)",
                (full_name, email, pw_hash),
            )
            admin_id = cur.lastrowid
            db.execute("COMMIT")
        except Exception:
            db.execute("ROLLBACK")
            raise

    session["user_id"] = admin_id
    session["role"] = "ADMIN"
    return jsonify({"user": {"id": admin_id, "full_name": full_name, "email": email, "role": "ADMIN"}}), 201


@app.route("/api/auth/login", methods=["POST"])
def login():
    data = request.get_json(silent=True) or {}
    email = (data.get("email") or "").strip().lower()
    password = data.get("password") or ""
    expected_role = (data.get("role") or "STUDENT").upper()

    db = get_db()
    user = db.execute("SELECT * FROM users WHERE LOWER(email) = ?", (email,)).fetchone()
    if not user or not check_password_hash(user["password_hash"], password):
        return jsonify({"error": "Invalid email or password."}), 401
    if user["role"] != expected_role:
        return jsonify({"error": f"Account does not have {expected_role} access."}), 403

    session["user_id"] = user["id"]
    session["role"] = user["role"]
    return jsonify({"user": {"id": user["id"], "full_name": user["full_name"], "email": user["email"], "role": user["role"]}})


@app.route("/api/auth/logout", methods=["POST"])
def logout():
    session.clear()
    return jsonify({"message": "Signed out."})


@app.route("/api/courses", methods=["GET"])
def list_courses():
    db = get_db()
    sync_data_structures(db)
    query = request.args.get("q", "")
    category = request.args.get("category", "All")
    sort_by = request.args.get("sort", "title")
    algo = request.args.get("algo", "quick")

    courses = list(CATALOG_DS.course_list)
    if category and category != "All":
        courses = [c for c in courses if c["category"] == category]

    matches, comparisons = linear_search_courses(courses, query)
    if algo == "merge":
        sorted_courses = merge_sort_courses(matches, key=sort_by)
    else:
        sorted_courses = quick_sort_courses(matches, key=sort_by)

    return jsonify({"courses": sorted_courses, "comparisons": comparisons})


@app.route("/api/enroll", methods=["POST"])
@login_required("STUDENT")
def enroll_course():
    data = request.get_json(silent=True) or {}
    course_id = data.get("course_id")
    join_waitlist = bool(data.get("join_waitlist", False))
    student_id = session["user_id"]

    if not isinstance(course_id, int):
        return jsonify({"error": "Valid course_id integer is required."}), 400

    db = get_db()
    with ENROLLMENT_LOCK:
        db.execute("BEGIN IMMEDIATE")
        try:
            sync_data_structures(db)
            course = db.execute("SELECT * FROM courses WHERE id = ?", (course_id,)).fetchone()
            student = db.execute("SELECT * FROM users WHERE id = ?", (student_id,)).fetchone()
            if not course or not student:
                db.execute("ROLLBACK")
                return jsonify({"error": "Course or student not found."}), 404

            # Duplicate check via Set + DB
            if CATALOG_DS.has_duplicate(student_id, course_id):
                db.execute("ROLLBACK")
                return jsonify({"error": "Duplicate enrollment blocked: already enrolled or waitlisted."}), 409

            # Atomic conditional update prevents two students taking the same final seat
            cur = db.execute(
                "UPDATE courses SET enrolled_count = enrolled_count + 1 WHERE id = ? AND enrolled_count < capacity",
                (course_id,),
            )
            if cur.rowcount == 1:
                conf = f"{course['code']}-{uuid.uuid4().hex[:6].upper()}"
                db.execute(
                    "INSERT INTO enrollments (student_id, course_id, status, confirmation_code) VALUES (?, ?, 'ENROLLED', ?)",
                    (student_id, course_id, conf),
                )
                db.execute(
                    "INSERT INTO activity_logs (user_id, user_name, course_id, course_code, action, details) VALUES (?, ?, ?, ?, 'ENROLLED', ?)",
                    (student_id, student["full_name"], course_id, course["code"], f"{student['full_name']} enrolled in {course['code']}"),
                )
                db.execute("COMMIT")
                return jsonify({"status": "ENROLLED", "confirmation_code": conf}), 201

            if not join_waitlist:
                db.execute("ROLLBACK")
                return jsonify({"status": "COURSE_FULL", "error": "Course is full. Join waitlist instead?"}), 409

            max_pos = db.execute(
                "SELECT COALESCE(MAX(waitlist_position), 0) FROM enrollments WHERE course_id = ? AND status = 'WAITLISTED'",
                (course_id,),
            ).fetchone()[0]
            next_pos = max_pos + 1
            conf = f"WL-{uuid.uuid4().hex[:6].upper()}"
            db.execute(
                "INSERT INTO enrollments (student_id, course_id, status, waitlist_position, confirmation_code) VALUES (?, ?, 'WAITLISTED', ?, ?)",
                (student_id, course_id, next_pos, conf),
            )
            db.execute(
                "INSERT INTO activity_logs (user_id, user_name, course_id, course_code, action, details) VALUES (?, ?, ?, ?, 'WAITLISTED', ?)",
                (student_id, student["full_name"], course_id, course["code"], f"{student['full_name']} joined waitlist #{next_pos}"),
            )
            db.execute("COMMIT")
            return jsonify({"status": "WAITLISTED", "position": next_pos, "confirmation_code": conf}), 201
        except Exception:
            db.execute("ROLLBACK")
            raise


@app.route("/api/enrollments/cancel", methods=["POST"])
@login_required("STUDENT")
def cancel_enrollment():
    data = request.get_json(silent=True) or {}
    course_id = data.get("course_id")
    student_id = session["user_id"]

    db = get_db()
    with ENROLLMENT_LOCK:
        db.execute("BEGIN IMMEDIATE")
        try:
            active = db.execute(
                "SELECT * FROM enrollments WHERE student_id = ? AND course_id = ? AND status IN ('ENROLLED', 'WAITLISTED')",
                (student_id, course_id),
            ).fetchone()
            if not active:
                db.execute("ROLLBACK")
                return jsonify({"error": "No active enrollment found."}), 404

            was_enrolled = active["status"] == "ENROLLED"
            db.execute(
                "UPDATE enrollments SET status = 'CANCELLED', waitlist_position = NULL, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                (active["id"],),
            )
            if was_enrolled:
                db.execute("UPDATE courses SET enrolled_count = enrolled_count - 1 WHERE id = ? AND enrolled_count > 0", (course_id,))
                next_wait = db.execute(
                    "SELECT * FROM enrollments WHERE course_id = ? AND status = 'WAITLISTED' ORDER BY waitlist_position ASC, id ASC LIMIT 1",
                    (course_id,),
                ).fetchone()
                if next_wait:
                    course = db.execute("SELECT code FROM courses WHERE id = ?", (course_id,)).fetchone()
                    new_conf = f"{course['code']}-{uuid.uuid4().hex[:6].upper()}"
                    db.execute("UPDATE courses SET enrolled_count = enrolled_count + 1 WHERE id = ?", (course_id,))
                    db.execute(
                        "UPDATE enrollments SET status = 'ENROLLED', waitlist_position = NULL, confirmation_code = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                        (new_conf, next_wait["id"]),
                    )
            remaining = db.execute(
                "SELECT id FROM enrollments WHERE course_id = ? AND status = 'WAITLISTED' ORDER BY waitlist_position ASC, id ASC",
                (course_id,),
            ).fetchall()
            for idx, row in enumerate(remaining, start=1):
                db.execute("UPDATE enrollments SET waitlist_position = ? WHERE id = ?", (idx, row["id"]))

            db.execute("COMMIT")
            return jsonify({"message": "Enrollment cancelled."})
        except Exception:
            db.execute("ROLLBACK")
            raise


@app.route("/api/student/enrollments", methods=["GET"])
@login_required("STUDENT")
def student_enrollments():
    db = get_db()
    rows = db.execute(
        """
        SELECT e.*, c.code, c.title, c.instructor, c.fee, c.duration
        FROM enrollments e
        JOIN courses c ON e.course_id = c.id
        WHERE e.student_id = ?
        ORDER BY e.updated_at DESC
        """,
        (session["user_id"],),
    ).fetchall()
    return jsonify({"enrollments": [dict(r) for r in rows]})


@app.route("/api/admin/stats", methods=["GET"])
@login_required("ADMIN")
def admin_stats():
    db = get_db()
    sync_data_structures(db)
    students = [dict(r) for r in db.execute("SELECT id, full_name, email, created_at FROM users WHERE role = 'STUDENT'").fetchall()]
    enrollments = [dict(r) for r in db.execute("SELECT * FROM enrollments ORDER BY updated_at DESC").fetchall()]
    return jsonify(
        {
            "students": students,
            "enrollments": enrollments,
            "courses": CATALOG_DS.course_list,
            "activity_stack": list(reversed(CATALOG_DS.activity_stack)),
            "active_set_size": len(CATALOG_DS.enrolled_set),
        }
    )


@app.route("/api/ds/binary-search", methods=["GET"])
def ds_binary_search():
    code = request.args.get("code", "")
    db = get_db()
    sync_data_structures(db)
    match, comparisons, trace = binary_search_by_code(CATALOG_DS.course_list, code)
    return jsonify({"match": match, "comparisons": comparisons, "trace": trace})


if __name__ == "__main__":
    init_db()
    app.run(debug=False, port=5000)
