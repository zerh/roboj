"""Makes the example check files and the database when it opens on a phone. Usage: python3 tools/ci-data.py <project>"""
import pathlib, shutil, sys

src = pathlib.Path(sys.argv[1]) / 'src/shop'
shutil.copy(pathlib.Path(__file__).parent / 'ci/DataCheck.java', src)
main = src / 'Shop.java'
text = main.read_text()
assert text.count('return new MainLayout();') == 1
main.write_text(text.replace('return new MainLayout();', 'DataCheck.run();\n        return new MainLayout();'))
