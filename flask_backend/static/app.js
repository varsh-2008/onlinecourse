async function loadCourses() {
  const q = document.getElementById("search-input").value;
  const sort = document.getElementById("sort-select").value;
  const res = await fetch(`/api/courses?q=${encodeURIComponent(q)}&sort=${encodeURIComponent(sort)}`);
  const data = await res.json();
  const grid = document.getElementById("course-grid");
  grid.replaceChildren();

  data.courses.forEach((course) => {
    const card = document.createElement("article");
    card.className = "card";

    const code = document.createElement("span");
    code.className = "pill";
    code.textContent = `${course.code} · $${course.fee}`;

    const title = document.createElement("h3");
    title.textContent = course.title;

    const desc = document.createElement("p");
    desc.textContent = course.description;

    const meta = document.createElement("small");
    const seatsLeft = Math.max(0, course.capacity - course.enrolled_count);
    meta.textContent = `${course.instructor} · ${course.duration} · ${seatsLeft}/${course.capacity} seats left`;

    const btn = document.createElement("button");
    btn.className = "btn";
    btn.textContent = seatsLeft === 0 ? "Join Waitlist" : "Enroll Now";
    btn.onclick = () => enrollCourse(course.id, seatsLeft === 0);

    card.append(code, title, desc, meta, btn);
    grid.appendChild(card);
  });
}

async function enrollCourse(courseId, joinWaitlist) {
  const res = await fetch("/api/enroll", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ course_id: courseId, join_waitlist: joinWaitlist }),
  });
  const data = await res.json();
  alert(data.confirmation_code ? `Confirmed: ${data.confirmation_code}` : (data.error || "Sign in first"));
  loadCourses();
}

document.getElementById("search-input").addEventListener("input", loadCourses);
document.getElementById("sort-select").addEventListener("change", loadCourses);
loadCourses();
