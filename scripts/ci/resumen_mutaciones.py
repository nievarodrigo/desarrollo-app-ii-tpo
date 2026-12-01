#!/usr/bin/env python3
"""Resumen del mutation testing (PIT) para el resumen del job de CI."""
import collections, xml.etree.ElementTree as ET
raiz = ET.parse("target/pit-reports/mutations.xml").getroot()
por = collections.Counter(m.get("status") for m in raiz.iter("mutation"))
total = sum(por.values()); muertos = por["KILLED"] + por["TIMED_OUT"]
print(f"## Mutation testing (PIT): {muertos}/{total} mutantes muertos = {muertos / total:.0%} (umbral 60 %)\n")
print("| Estado | Cantidad |\n|---|---|")
for estado, n in por.most_common():
    print(f"| {estado} | {n} |")
