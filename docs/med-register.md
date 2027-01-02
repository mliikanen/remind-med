# The medicine register

A label's six-digit pack number (VNR) tells the med's name and strength. They come from `androidApp/src/main/assets/med-register.tsv`, which
is in the app, so that it works offline. The source is the basic register in Fimea's open data, which Fimea updates twice a month.

To update it, which is worth doing now and then, as a med newer than the file isn't known by name:

```
scripts/update-med-register.py
git diff --stat
```

It downloads 200 MB and needs only Python. Send the change as a pull request.

The first line is the register's date, which the settings show. Each of the others is a pack: its number, and the med's name, strength and
active ingredient, separated by tabs. It has the packs of human medicines that are on sale or were withdrawn within about five years. A
number that means several meds is left out.
