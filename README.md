<p align="center">
  <img src="docs/logo.png" width="112" alt="SpaceGoat icon">
</p>

<h1 align="center">SpaceGoat Mobile</h1>
<p align="center"><b>See what is filling up your Android phone, then free the space.</b></p>

## The problem

Your phone says storage is full, but you don't know why.
Big videos hide in folders. Old downloads and junk pile up on their own.

## How SpaceGoat works

1. It reads every folder on your phone storage.
2. It adds up the size of each folder.
3. It shows the biggest folders first, as a list and as rings.
4. It finds junk files and copies of the same file.
5. You pick what to delete.

## How to use it

1. Download **SpaceGoat-Mobile.apk** from [Releases](../../releases/latest) and open it on your phone to install.
2. Open SpaceGoat and tap **Allow access**. Turn on "All files access" for SpaceGoat, then go back.
3. Tap **Scan my phone**.
4. Use the tabs at the bottom:
   - **Explore:** open the biggest folders and see what's inside.
   - **Clean up:** delete junk like thumbnail caches, old app installers and empty folders.
   - **Duplicates:** find the same file saved more than once.
   - **Biggest:** the 200 largest files.
5. Tick what you don't need and tap **Delete**.

Deleted files can't be brought back, so SpaceGoat always asks first. Android's own folders are locked.

Works with TalkBack: each row is read as one short sentence.

Needs Android 8 or newer.

## Problems I faced

- **Getting access.** New Android versions hide most files from apps. SpaceGoat has to ask for "All files access", which you turn on once in Settings.
- **Some folders stay hidden.** Android never lets apps look inside other apps' private folders. To clear those, SpaceGoat opens Android's own "clear app caches" screen.
- **Speed.** Reading every folder one by one was slow. Now it reads several folders at the same time.
- **Counting twice.** Some folders are only links to other folders. SpaceGoat skips them so sizes stay right.
- **No Recycle Bin.** Phones can't undo a delete, so SpaceGoat asks first and never touches Android's main folders.
- **Real duplicates.** Two files with the same name are not always the same. SpaceGoat checks what is inside each file.

## License

MIT
