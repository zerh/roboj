"""The pieces of code of components.en.md that have a picture. They are written once and used by build.py, shots.py and check.py."""
import pathlib, re

HERE = pathlib.Path(__file__).parent
FENCE = re.compile(r'^```([\w=]*)\n(.*?)^```$', re.S | re.M)
# A piece and the styles that come right after it, or any other block.
WITH_STYLES = re.compile(r'^```(piece_\w+)\n(.*?)^```$(?:\n\n```css\n(.*?)^```$)?|^```([\w=]*)\n(.*?)^```$', re.S | re.M)

# Those that show something in the lower half of the screen.
LOW = {'select_open', 'dates_open'}


def pieces():
    """(name, java, css) of each one, with the texts still in both languages."""
    text = (HERE / 'components.en.md').read_text()
    return [(m.group(1).removeprefix('piece_'), m.group(2), m.group(3) or '') for m in WITH_STYLES.finditer(text) if m.group(1)]


def screen(java):
    """The screen that shows a piece. Its code goes in the constructor."""
    return 'public class Piece extends Screen {\n    Piece() {\n' + java + '    }\n}\n'
