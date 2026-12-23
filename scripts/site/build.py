"""Builds the website in docs/ (GitHub Pages) from these page sources.

    python3 scripts/site/build.py

The output is plain static HTML; docs/assets/site.css and site.js are edited directly.
"""
import os, sys
here = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, here)
import p_index, p_features, p_guide, p_faq, p_rest

out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(here, "..", "..", "docs")
p_index.build(out); p_features.build(out); p_guide.build(out); p_faq.build(out)
p_rest.download(out); p_rest.changelog(out); p_rest.privacy(out); p_rest.notfound(out)
print("Built the site in", os.path.normpath(out))
