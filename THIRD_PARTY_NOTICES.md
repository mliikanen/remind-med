# Third-party notices

## Launcher icon

`androidApp/src/main/res/drawable/ic_launcher_foreground.xml` and `ic_launcher_monochrome.xml` are adapted from
[Notification](https://www.svgrepo.com/svg/101469/notification) in SVG Repo's "Communication 3" collection, under the
[SVG Repo License](https://www.svgrepo.com/page/licensing/#SVG%20Repo): free to use and adapt, commercially too,
without required attribution. Checked 2027-01-01.

## Medicine register

`androidApp/src/main/assets/med-register.tsv` is made from the basic register (Perusrekisteri) in the
[open data of Fimea](https://fimea.fi/en/about_us/open-data), the Finnish Medicines Agency, under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). `scripts/update-med-register.py` leaves out most of it: see
`docs/med-register.md`. The app's settings name the source and its date. Checked 2027-01-02.

## ML Kit

The app includes Google's ML Kit text recognition, which reads labels on the phone, under the
[ML Kit terms](https://developers.google.com/ml-kit/terms). It
[sends Google statistics about its use](https://developers.google.com/ml-kit/android-data-disclosure), which the app's settings tell.
Checked 2027-01-02.

## Firebase and Google sign-in

The app includes Google's Firebase Authentication and Cloud Firestore, used only after signing in, under the
[Firebase terms](https://firebase.google.com/terms), and Google's sign-in, under the
[Google APIs terms](https://developers.google.com/terms). Checked 2027-01-02.
