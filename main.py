import json
import os
import sys

TODO_FILE = "tasks.json"


def load_tasks():
    if not os.path.exists(TODO_FILE):
        return []
    with open(TODO_FILE, "r", encoding="utf-8") as f:
        return json.load(f)


def save_tasks(tasks):
    with open(TODO_FILE, "w", encoding="utf-8") as f:
        json.dump(tasks, f, indent=2)


def add_task(description):
    tasks = load_tasks()
    new_id = max([t["id"] for t in tasks], default=0) + 1
    tasks.append({"id": new_id, "description": description, "done": False})
    save_tasks(tasks)
    print(f"Added: {description}")


def list_tasks():
    tasks = load_tasks()
    if not tasks:
        print("No tasks.")
        return
    for t in tasks:
        status = "\u2713" if t["done"] else " "
        print(f"[{status}] {t['id']}. {t['description']}")


def done_task(task_id):
    tasks = load_tasks()
    for t in tasks:
        if t["id"] == task_id:
            t["done"] = True
            save_tasks(tasks)
            print(f"Marked task {task_id} as done.")
            return
    print(f"Task {task_id} not found.")


def main():
    if len(sys.argv) < 2:
        print("Usage: python main.py [add|list|done] ...")
        return
    command = sys.argv[1]
    if command == "add" and len(sys.argv) > 2:
        add_task(" ".join(sys.argv[2:]))
    elif command == "list":
        list_tasks()
    elif command == "done" and len(sys.argv) > 2:
        try:
            done_task(int(sys.argv[2]))
        except ValueError:
            print("Invalid task ID.")
    else:
        print("Unknown command.")


if __name__ == "__main__":
    main()
