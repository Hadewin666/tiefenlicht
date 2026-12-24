"""Cuts the two weights the launcher needs out of the variable Jura font."""
import sys
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer
from fontTools import subset
src, out = sys.argv[1:3]
for name, w in (("light", 300), ("semibold", 600)):
    f = instancer.instantiateVariableFont(TTFont(src), {"wght": w})
    s = subset.Subsetter(subset.Options(layout_features=["kern", "mark", "ccmp"]))
    s.populate(unicodes=[*range(0x20, 0x250), *range(0x370, 0x530), *range(0x2010, 0x2040), 0x20AC, 0x2122] if name != "light" else [*range(0x20, 0x7F)])
    s.subset(f)
    f.save(f"{out}/jura_{name}.ttf")
