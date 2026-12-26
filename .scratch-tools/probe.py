import importlib.util
for m in ("fitz", "pypdf", "pdfplumber", "pdfminer", "PIL"):
    print(m, importlib.util.find_spec(m) is not None)
