import json
import os
import tempfile

import main


def test_add_and_list(tmp_path, capsys, monkeypatch):
    todo_file = tmp_path / "tasks.json"
    monkeypatch.setattr(main, "TODO_FILE", str(todo_file))

    main.add_task("Buy milk")
    main.list_tasks()
    captured = capsys.readouterr()
    assert "Buy milk" in captured.out

    with open(todo_file, "r", encoding="utf-8") as f:
        tasks = json.load(f)
    assert len(tasks) == 1
    assert tasks[0]["description"] == "Buy milk"
    assert tasks[0]["done"] is False


def test_done_task(tmp_path, capsys, monkeypatch):
    todo_file = tmp_path / "tasks.json"
    monkeypatch.setattr(main, "TODO_FILE", str(todo_file))

    main.add_task("Wash car")
    main.done_task(1)
    captured = capsys.readouterr()
    assert "Marked task 1 as done." in captured.out

    with open(todo_file, "r", encoding="utf-8") as f:
        tasks = json.load(f)
    assert tasks[0]["done"] is True
