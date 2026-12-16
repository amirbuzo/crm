"""Compatibility entry point; runs the single-backend live regression suite."""
import runpy
from pathlib import Path
runpy.run_path(str(Path(__file__).with_name('verify_app.py')),run_name='__main__')
