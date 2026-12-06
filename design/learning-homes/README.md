# Learning homes and study studio (approved 2026-12-02)

Source of truth for the two Learning homes and the study studio. From the approved canvas
"MeetingMind: Learning homes redesign". Each `.dc.html` is one phone screen, 390 dp wide. Build with `MM`
tokens and `core/ui/mm` components, never by copying these colours or sizes. **Every screen works in light
and dark** (founder, 2026-12-02); the evening home keeps its night-sky card in both.

| File | Screen | Compose |
|---|---|---|
| Main.dc.html | Learn home style, evening ("study night") | `feature/learn/mainhome` |
| HomeMorning.dc.html | Learn home style, class-day morning | `feature/learn/mainhome` |
| HomeFirstDay.dc.html | Learn home style, first day (setup) | `feature/learn/mainhome` |
| SpaceHome.dc.html | Learning space home: shelf, slipping ideas, practise by type, lectures | `feature/learn/ui/home` |
| SpaceExamWeek.dc.html | Learning space home when an exam is within 14 days | `feature/learn/ui/home` |
| SpaceEmpty.dc.html | Learning space home with no courses | `feature/learn/ui/home` |
| StudioMath.dc.html (+Dark) | Study studio, a quantitative lecture: chart, formula, worked problem, table, read the graph | `feature/learn/ui/lesson` |
| StudioHistory.dc.html (+Dark) | Study studio, a humanities lecture: timeline, cards, views, argue a point, put in order | `feature/learn/ui/lesson` |

Data shapes: `feature/learn/StudyBlocks.kt` (blocks, checks, subject style) and `LearnContract.kt`.

Decisions that go with the design:
- The studio is a view of the note: tabs **Notes · Study · Practice** at the top of both the note and the lesson.
- Titles always come from the note. Renaming in Learning renames the note.
- Questions follow how the subject is examined (`SubjectStyle`). Definition questions only for terms the
  lecturer stressed. Every question points to where the lecture answers it, or it is dropped. No template
  cards ("Define X and explain its significance").
