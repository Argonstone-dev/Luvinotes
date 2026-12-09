# Task Manager CLI

A simple command-line task manager written in Python.

## Usage

```bash
python main.py add "Buy groceries"
python main.py list
python main.py done 1
```

## Commands

- `add <description>` - Add a new task
- `list` - List all tasks
- `done <id>` - Mark a task as done

## CI

This project uses GitHub Actions to build and test on every push.
See `.github/workflows/build.yml`.
