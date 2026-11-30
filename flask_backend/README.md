# CourseHub — Online Course Registration & Enrollment System

## Android App (Primary Runtime)
The Jetpack Compose + Room SQLite Android application lives in `/app/` and builds directly with Gradle.

## Python Flask + SQLite Companion Backend (`/flask_backend/`)
To run the standalone Python Flask + SQLite web version locally:

```bash
cd flask_backend
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
python app.py
```

Then open `http://127.0.0.1:5000`.
