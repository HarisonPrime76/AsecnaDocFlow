[Setup]
AppName=AsecnaDocFlow
AppVersion=1.0.0
AppPublisher=ASECNA
DefaultDirName={autopf}\AsecnaDocFlow
DefaultGroupName=AsecnaDocFlow
OutputDir=target\installer
OutputBaseFilename=AsecnaDocFlow-Setup-1.0.0
SetupIconFile=C:\Users\Ivan Elric\AppData\Local\Programs\Inno Setup 7\SetupClassicIcon.ico
UninstallDisplayIcon={app}\AsecnaDocFlow.exe
Compression=lzma2
SolidCompression=yes
ArchitecturesInstallIn64BitMode=x64compatible

[Files]
Source: "target\dist\AsecnaDocFlow\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\AsecnaDocFlow"; Filename: "{app}\AsecnaDocFlow.exe"; IconFilename: "{app}\AsecnaDocFlow.exe"
Name: "{autodesktop}\AsecnaDocFlow"; Filename: "{app}\AsecnaDocFlow.exe"; IconFilename: "{app}\AsecnaDocFlow.exe"

[Run]
Filename: "{app}\AsecnaDocFlow.exe"; Description: "Lancer AsecnaDocFlow"; Flags: nowait postinstall skipifsilent
