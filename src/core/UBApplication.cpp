/*
 * Copyright (C) 2015-2022 Département de l'Instruction Publique (DIP-SEM)
 *
 * Copyright (C) 2013 Open Education Foundation
 *
 * Copyright (C) 2010-2013 Groupement d'Intérêt Public pour
 * l'Education Numérique en Afrique (GIP ENA)
 *
 * This file is part of OpenBoard.
 *
 * OpenBoard is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3 of the License,
 * with a specific linking exception for the OpenSSL project's
 * "OpenSSL" library (or with modified versions of it that use the
 * same license as the "OpenSSL" library).
 *
 * OpenBoard is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with OpenBoard. If not, see <http://www.gnu.org/licenses/>.
 */




#include "UBApplication.h"
#include "UBDiagnostics.h"

#include <QtGui>
#include <QtXml>
#include <QFontDatabase>
#include <QSettings>
#include <QStyleHints>
#include <QStyleFactory>

#include "frameworks/UBPlatformUtils.h"
#include "frameworks/UBFileSystemUtils.h"
#include "frameworks/UBStringUtils.h"

#include "UBSettings.h"
#include "UBSetting.h"
#include "UBPersistenceManager.h"
#include "UBDocumentManager.h"
#include "UBPreferencesController.h"
#include "UBIdleTimer.h"
#include "UBApplicationController.h"
#include "UBShortcutManager.h"

#include "board/UBBoardController.h"
#include "board/UBDrawingController.h"
#include "board/UBBoardView.h"
#include "board/UBBoardPaletteManager.h"
#ifndef UB_NO_WEBENGINE
#include "web/UBWebController.h"
#endif

#include "document/UBDocumentController.h"
#include "document/UBDocumentProxy.h"

#include "gui/UBMainWindow.h"
#include "gui/UBResources.h"
#include "gui/UBThumbnail.h"
#include "gui/UBStartupHintsPalette.h"

#include "ui_mainWindow.h"

#include "frameworks/UBCryptoUtils.h"
#include "tools/UBToolsManager.h"

#include "UBDisplayManager.h"
#include "gui/UBMainMenu.h"
#ifdef Q_OS_ANDROID
#include <QDialog>
#include "gui/UBAndroidStartScreen.h"
#endif

#include <QDir>
#include <QFileInfo>
#include <QTimer>
#include <QProcess>

#include "core/memcheck.h"
#include "gui/UBTheme.h"

QPointer<QUndoStack> UBApplication::undoStack;

UBDisplayManager* UBApplication::displayManager = nullptr;
UBApplicationController* UBApplication::applicationController = 0;
UBBoardController* UBApplication::boardController = 0;
UBWebController* UBApplication::webController = 0;
UBDocumentController* UBApplication::documentController = 0;

UBMainWindow* UBApplication::mainWindow = 0;

bool UBApplication::isClosing = false;

const QString UBApplication::mimeTypeUniboardDocument = QString("application/vnd.mnemis-uniboard-document");
const QString UBApplication::mimeTypeUniboardPage = QString("application/vnd.mnemis-uniboard-page");
const QString UBApplication::mimeTypeUniboardPageItem =  QString("application/vnd.mnemis-uniboard-page-item");
const QString UBApplication::mimeTypeUniboardPageThumbnail = QString("application/vnd.mnemis-uniboard-thumbnail");

QString UBApplication::fileToOpen = "";

#if defined(Q_OS_OSX) || (defined(Q_OS_LINUX) && !defined(Q_OS_ANDROID))
bool bIsMinimized = false;
#endif

QObject* UBApplication::staticMemoryCleaner = 0;


#ifdef UB_NO_SINGLEAPPLICATION
UBApplication::UBApplication(const QString &id, int &argc, char **argv) : QApplication(argc, argv)
#else
UBApplication::UBApplication(const QString &id, int &argc, char **argv) : SingleApplication(argc, argv, true)
#endif
  , mPreferencesController(NULL)
  , mApplicationTranslator(NULL)
  , mQtGuiTranslator(NULL)
{
    Q_UNUSED(id)
    staticMemoryCleaner = new QObject(0); // deleted in UBApplication destructor

    setOrganizationName("LibertyBoard");
    setOrganizationDomain("github.com/inversorchileno");
    setApplicationName("LibertyBoard");
    // The name shown; the one above keeps the folders of the documents and the settings.
    setApplicationDisplayName("Master Board");

    // The theme "as the system" follows the choice of the system, noted
    // before Master Board puts its own.
    UBTheme::noteSystemScheme();

#if (QT_VERSION >= QT_VERSION_CHECK(6, 8, 0))
    // The style sheets of Master Board are made for a light theme: the dark
    // mode of Windows would put dark text on dark backgrounds.
    QGuiApplication::styleHints()->setColorScheme(Qt::ColorScheme::Light);
#endif

#ifdef Q_OS_OSX
    // With Qt 6.9 on macOS 15 (at least), icons aren't shown in menus. This forces their display.
    QCoreApplication::setAttribute(Qt::AA_DontShowIconsInMenus, false);
#endif

    QString version = UBVERSION;
    if(version.endsWith("."))
        version = version.left(version.length()-1);
    setApplicationVersion(version);

    QStringList args = arguments();

    mIsVerbose = args.contains("-v")
        || args.contains("-verbose")
        || args.contains("verbose")
        || args.contains("-log")
        || args.contains("log");


#ifdef Q_OS_ANDROID
    UBPlatformUtils::init();
#endif

    setupTranslators(args);

    UBResources::resources();

    if (!undoStack)
        undoStack = new QUndoStack(staticMemoryCleaner);

#ifndef Q_OS_ANDROID
    UBPlatformUtils::init();
#endif

    UBSettings *settings = UBSettings::settings();

    connect(settings->appToolBarPositionedAtTop, SIGNAL(changed(QVariant)), this, SLOT(toolBarPositionChanged(QVariant)));
    connect(settings->appToolBarDisplayText, SIGNAL(changed(QVariant)), this, SLOT(toolBarDisplayTextChanged(QVariant)));
#ifndef UB_NO_SINGLEAPPLICATION
    connect(this, &SingleApplication::receivedMessage, this, &UBApplication::handleOpenMessage);
#endif
    updateProtoActionsState();

#ifndef Q_OS_OSX
    setWindowIcon(QIcon(":/images/OpenBoard.png"));
#endif

    setStyle("fusion");

    QString css = UBFileSystemUtils::readTextFile(UBPlatformUtils::applicationEtcDirectory() + "/"+ qApp->applicationName()+".css");
    if (css.length() > 0)
        setStyleSheet(css);

    QApplication::setStartDragDistance(8); // default is 4, and is a bit small for tablets

    installEventFilter(this);

}


UBApplication::~UBApplication()
{
    UBPlatformUtils::destroy();

    UBFileSystemUtils::deleteAllTempDirCreatedDuringSession();

    delete mainWindow;
    mainWindow = 0;

    UBPersistenceManager::destroy();

    UBDownloadManager::destroy();

    UBDrawingController::destroy();

    UBSettings::destroy();

    UBCryptoUtils::destroy();

    UBToolsManager::destroy();

    if(mApplicationTranslator != NULL){
        delete mApplicationTranslator;
        mApplicationTranslator = NULL;
    }
    if(mQtGuiTranslator!=NULL){
        delete mQtGuiTranslator;
        mQtGuiTranslator = NULL;
    }

    delete staticMemoryCleaner;
    staticMemoryCleaner = 0;
}

QString UBApplication::checkLanguageAvailabilityForSankore(QString &language)
{
    QStringList availableTranslations = UBPlatformUtils::availableTranslations();

    if(availableTranslations.contains(language,Qt::CaseInsensitive))
        return language;
    else{
        if(language.length() > 2){
            QString shortLanguageCode = language.left(2);

            foreach (const QString &str, availableTranslations) {
                       if (str.contains(shortLanguageCode))
                           return shortLanguageCode;
                   }

        }
    }
    return QString("");
}

void UBApplication::setupTranslators(QStringList args)
{
    QString forcedLanguage("");
    if(args.contains("-lang"))
        forcedLanguage=args.at(args.indexOf("-lang") + 1);
    else
    {
        // The language chosen in the preferences. The settings object is
        // not created yet, so its file is read directly.
        const QString userConfig = UBSettings::userDataDirectory() + "/" + applicationName() + "User.config";
        forcedLanguage = QSettings(userConfig, QSettings::IniFormat).value("App/PreferredLanguage").toString();
    }
// TODO claudio: this has been commented because some of the translation seem to be loaded at this time
//               especially tools name. This is a workaround and we have to be able to load settings without
//               impacting the translations
//    else{
//        QString setLanguage = UBSettings::settings()->appPreferredLanguage->get().toString();
//        if(!setLanguage.isEmpty())
//            forcedLanguage = setLanguage;
//    }

    QString language("");

    if(!forcedLanguage.isEmpty())
        language = checkLanguageAvailabilityForSankore(forcedLanguage);

    if(language.isEmpty()){
        QString systemLanguage = UBPlatformUtils::systemLanguage();
        language = checkLanguageAvailabilityForSankore(systemLanguage);
    }

    if(language.isEmpty()){
        language = "en_US";
        //fallback if no translation are available
    }
    else{
        mApplicationTranslator = new QTranslator(this);
        mQtGuiTranslator = new QTranslator(this);

        if (mApplicationTranslator->load(UBPlatformUtils::translationPath(QString("OpenBoard_"),language)))
            installTranslator(mApplicationTranslator);

        // The texts of Qt itself, like the buttons Save, Discard and Cancel
        // of the questions. qtbase holds them all; qt_ only lists the
        // catalogues of every Qt module and fails to load when one is not
        // shipped, as on Windows.
        QString qtGuiTranslationPath = UBPlatformUtils::translationPath("qtbase_", language);

        if(!QFile(qtGuiTranslationPath).exists())
        {
            qtGuiTranslationPath = UBPlatformUtils::translationPath("qtbase_", language.left(2));

            if(!QFile(qtGuiTranslationPath).exists())
            {
                qtGuiTranslationPath = "";
            }
        }

        QLocale locale(language);
#if (QT_VERSION >= QT_VERSION_CHECK(6, 0, 0))
        QString qtTranslationPath = QLibraryInfo::path(QLibraryInfo::TranslationsPath);
#else
        QString qtTranslationPath = QLibraryInfo::location(QLibraryInfo::TranslationsPath);
#endif
        bool loaded = false;

        if (qtGuiTranslationPath.isEmpty())
        {
            loaded = mQtGuiTranslator->load(locale, "qtbase", "_", qtTranslationPath, ".qm");
        }
        else
        {
            loaded = mQtGuiTranslator->load(qtGuiTranslationPath);
        }

        if (loaded)
        {
            qDebug() << "Loaded Qt Gui translations";
            installTranslator(mQtGuiTranslator);
        }
        else
        {
            qWarning() << "Qt gui translations in " << language << " are not available or could not be loaded";
        }

        // QtWebEngine translations
        QTranslator* qtWebEngineTranslator = new QTranslator(this);
        loaded = qtWebEngineTranslator->load(locale, "qtwebengine", "_", qtTranslationPath, ".qm");

        if (loaded)
        {
            qDebug() << "Loaded QtWebengine translations";
            installTranslator(qtWebEngineTranslator);
        }
        else
        {
            qWarning() << "QtWebEngine translations in " << language << " are not available or could not be loaded";
        }
    }

    QLocale::setDefault(QLocale(language));
    qDebug() << "Running application in:" << language;
}

/** @brief The program of the versions called LibertyBoard, left in the folder of Master Board, goes. */
static void removeOldProgram()
{
#ifdef Q_OS_WIN
    const QFileInfo running(QCoreApplication::applicationFilePath());

    if (running.fileName().compare("LibertyBoard.exe", Qt::CaseInsensitive) != 0)
    {
        QFile::remove(running.absolutePath() + "/LibertyBoard.exe");
    }
#endif
}

int UBApplication::exec(const QString& pFileToImport)
{
    // The diagnostic log, when it is on: before anything may go wrong.
    UBDiagnostics::start();

    // A few seconds after the start, once nothing uses it any more.
    QTimer::singleShot(5000, qApp, &removeOldProgram);

    QPixmapCache::setCacheLimit(1024 * 100);

#ifdef Q_OS_ANDROID
    int androidStartChoice = 0;
    QString androidStartFile;
    if (pFileToImport.isEmpty())
    {
        UBAndroidStartScreen hub(nullptr);
        hub.showFullScreen();
        if (hub.exec() == QDialog::Accepted)
        {
            androidStartChoice = static_cast<int>(hub.choice());
            androidStartFile = hub.selectedFilePath();
        }
    }
#endif

    displayManager = new UBDisplayManager(staticMemoryCleaner);

    if (UBSettings::settings()->appRunInWindow->get().toBool()) {
        mainWindow = new UBMainWindow(0,
                Qt::Window |
                Qt::WindowCloseButtonHint |
                Qt::WindowMinimizeButtonHint |
                Qt::WindowMaximizeButtonHint |
                Qt::WindowShadeButtonHint
        ); // deleted by application destructor
    } else {
        mainWindow = new UBMainWindow(0, Qt::FramelessWindowHint); // deleted by application destructor
    }

    mainWindow->setAttribute(Qt::WA_NativeWindow, true);

    mainWindow->actionCopy->setShortcuts(QKeySequence::Copy);
    mainWindow->actionPaste->setShortcuts(QKeySequence::Paste);
    mainWindow->actionCut->setShortcuts(QKeySequence::Cut);

    UBThumbnailUI::_private::initCatalog();

    connect(mainWindow->actionBoard, SIGNAL(triggered()), this, SLOT(showBoard()));
    connect(mainWindow->actionWeb, SIGNAL(triggered()), this, SLOT(showInternet()));
    connect(mainWindow->actionWeb, SIGNAL(triggered()), this, SLOT(stopScript()));
    connect(mainWindow->actionDocument, SIGNAL(triggered()), this, SLOT(showDocument()));
    connect(mainWindow->actionDocument, SIGNAL(triggered()), this, SLOT(stopScript()));
    connect(mainWindow->actionQuit, SIGNAL(triggered()), this, SLOT(closing()));
    connect(mainWindow, SIGNAL(closeEvent_Signal(QCloseEvent*)), this, SLOT(closeEvent(QCloseEvent*)));

    boardController = new UBBoardController(mainWindow);
    boardController->init();

#ifndef UB_NO_WEBENGINE
    webController = new UBWebController(mainWindow);
#endif
    documentController = new UBDocumentController(mainWindow);

    UBDrawingController::drawingController()->setStylusTool((int)UBStylusTool::Pen);

    applicationController = new UBApplicationController(boardController->controlView(),
                                                        boardController->displayView(),
                                                        mainWindow,
                                                        staticMemoryCleaner,
                                                        boardController->paletteManager()->rightPalette());


    // Before the file to open, so that its tab knows the file.
    UBMainMenu* mainMenu = new UBMainMenu(mainWindow);
    connect(applicationController, &UBApplicationController::mainModeChanged, mainMenu, &UBMainMenu::onMainModeChanged);

    if (!UBApplication::fileToOpen.isEmpty())
    {
        if (!UBApplication::fileToOpen.endsWith("ubx"))
           applicationController->importFile(UBApplication::fileToOpen);
        else
            applicationController->showMessage(tr("Cannot open your UBX file directly. Please import it in Documents mode instead"), false);
    }

    connect(applicationController, SIGNAL(mainModeChanged(UBApplicationController::MainMode)),
            boardController->paletteManager(), SLOT(slot_changeMainMode(UBApplicationController::MainMode)));

    connect(applicationController, SIGNAL(desktopMode(bool)),
            boardController->paletteManager(), SLOT(slot_changeDesktopMode(bool)));


    connect(applicationController, SIGNAL(mainModeChanged(UBApplicationController::MainMode))
          , boardController,       SLOT(appMainModeChanged(UBApplicationController::MainMode)));

    connect(mainWindow->actionDesktop, SIGNAL(triggered(bool)), applicationController, SLOT(showDesktop(bool)));
    connect(mainWindow->actionDesktop, SIGNAL(triggered(bool)), this, SLOT(stopScript()));
#if defined(Q_OS_OSX) || (defined(Q_OS_LINUX) && !defined(Q_OS_ANDROID))
    connect(mainWindow->actionHideApplication, SIGNAL(triggered()), this, SLOT(showMinimized()));
#else
    connect(mainWindow->actionHideApplication, SIGNAL(triggered()), mainWindow, SLOT(showMinimized()));
#endif

    mPreferencesController = new UBPreferencesController(mainWindow);

    connect(mainWindow->actionPreferences, SIGNAL(triggered()), mPreferencesController, SLOT(show()));
    // The update check of Master Board is connected by UBMainMenu.


    toolBarPositionChanged(UBSettings::settings()->appToolBarPositionedAtTop->get());

    bool bUseMultiScreen = UBSettings::settings()->appUseMultiscreen->get().toBool();
    mainWindow->actionMultiScreen->setChecked(bUseMultiScreen);
    connect(mainWindow->actionMultiScreen, SIGNAL(triggered(bool)), applicationController, SLOT(useMultiScreen(bool)));
    connect(mainWindow->actionWidePageSize, SIGNAL(triggered(bool)), boardController, SLOT(setWidePageSize(bool)));
    connect(mainWindow->actionRegularPageSize, SIGNAL(triggered(bool)), boardController, SLOT(setRegularPageSize(bool)));
    connect(mainWindow->actionCustomPageSize, &QAction::triggered, boardController, &UBBoardController::setCustomPageSize);

    connect(mainWindow->actionCut, SIGNAL(triggered()), applicationController, SLOT(actionCut()));
    connect(mainWindow->actionCopy, SIGNAL(triggered()), applicationController, SLOT(actionCopy()));
    connect(mainWindow->actionPaste, SIGNAL(triggered()), applicationController, SLOT(actionPaste()));

    applicationController->initScreenLayout(bUseMultiScreen);
    boardController->setupLayout();

    if (pFileToImport.length() > 0)
    {
        if (!pFileToImport.endsWith("ubx"))
            applicationController->importFile(pFileToImport);
        else
            applicationController->showMessage(tr("Cannot open your UBX file directly. Please import it in Documents mode instead"), false);
    }

#ifdef Q_OS_ANDROID
    applicationController->showBoard();
    if (pFileToImport.isEmpty() && androidStartChoice != 0)
    {
        mainMenu->applyAndroidStartChoice(androidStartChoice, androidStartFile);
    }
#elif defined(UB_NO_DESKTOP_MODE)
    if (UBSettings::settings()->appStartMode->get().toInt() == 2)
        applicationController->showDocument();
    else
        applicationController->showBoard();
#else
    if (UBSettings::settings()->appStartMode->get().toInt() == 1)
        applicationController->showDesktop();
    else if (UBSettings::settings()->appStartMode->get().toInt() == 2)
        applicationController->showDocument();
    else
        applicationController->showBoard();
#endif

#ifndef UB_NO_WEBENGINE
    if(UBSettings::settings()->appStartupHintsEnabled->get().toBool())
    {
        UBApplication::boardController->paletteManager()->tipsPalette()->show();
    }
#endif

    emit UBDrawingController::drawingController()->colorPaletteChanged();

    onScreenCountChanged(displayManager->numScreens());
    connect(displayManager, SIGNAL(availableScreenCountChanged(int)), this, SLOT(onScreenCountChanged(int)));

    // Once the menus are made: the functions used. The report of a close
    // follows the offer to open the documents again (UBDocumentTabs).
    QTimer::singleShot(2000, qApp, []() { UBDiagnostics::followActions(); });

    return QApplication::exec();
}

void UBApplication::onScreenCountChanged(int newCount)
{
    mainWindow->actionMultiScreen->setEnabled(newCount > 1);
}

void UBApplication::showMinimized()
{
#ifdef Q_OS_OSX
    mainWindow->hide();
    bIsMinimized = true;
#elif defined(Q_OS_LINUX) && !defined(Q_OS_ANDROID)
    mainWindow->showMinimized();
    bIsMinimized = true;
#endif

}


void UBApplication::startScript()
{
    this->boardController->freezeW3CWidgets(false);
}

void UBApplication::stopScript()
{
    this->boardController->freezeW3CWidgets(true);
}

void UBApplication::showBoard()
{
    applicationController->showBoard();
}

void UBApplication::showInternet()
{
#ifndef UB_NO_WEBENGINE
    applicationController->showInternet();
    webController->showTabAtTop(true);
#endif
}

void UBApplication::showDocument()
{
    applicationController->showDocument();
}

int UBApplication::toolBarHeight()
{
    return mainWindow->boardToolBar->rect().height();
}


void UBApplication::toolBarPositionChanged(QVariant topOrBottom)
{
    Qt::ToolBarArea area;

    if (topOrBottom.toBool())
        area = Qt::TopToolBarArea;
    else
        area = Qt::BottomToolBarArea;

    // The tabs of the open documents first, on a row of their own above the toolbar.
    if (QToolBar* documentTabs = mainWindow->findChild<QToolBar*>("documentTabsToolBar"))
    {
        mainWindow->addToolBar(area, documentTabs);
        mainWindow->addToolBarBreak(area);
    }

    mainWindow->addToolBar(area, mainWindow->boardToolBar);
    mainWindow->addToolBar(area, mainWindow->webToolBar);
    mainWindow->addToolBar(area, mainWindow->documentToolBar);

#ifndef UB_NO_WEBENGINE
    if (webController)
        webController->showTabAtTop(topOrBottom.toBool());
#endif

}


void UBApplication::toolBarDisplayTextChanged(QVariant display)
{
    Qt::ToolButtonStyle toolButtonStyle = display.toBool() ? Qt::ToolButtonTextUnderIcon : Qt::ToolButtonIconOnly;
    mainWindow->boardToolBar->setToolButtonStyle(toolButtonStyle);
    mainWindow->webToolBar->setToolButtonStyle(toolButtonStyle);
    mainWindow->documentToolBar->setToolButtonStyle(toolButtonStyle);
}


void UBApplication::closeEvent(QCloseEvent *event)
{
    Q_UNUSED(event);

    closing();
}

void UBApplication::closing()
{
    isClosing = true;

    if (UBSettings::settings()->emptyTrashForOlderDocuments->get().toBool())
    {
        UBDocumentTreeModel *docModel = UBPersistenceManager::persistenceManager()->mDocumentTreeStructureModel;
        documentController->deleteDocumentsInFolderOlderThan(docModel->trashIndex(), UBSettings::settings()->emptyTrashDaysValue->get().toInt());
        if (docModel->hasChildren(docModel->trashIndex()))
            documentController->deleteEmptyFolders(docModel->trashIndex());
    }

    if (boardController)
        boardController->closing();

    if (applicationController)
        applicationController->closing();

#ifndef UB_NO_WEBENGINE
    if (webController)
        webController->closing();
#endif

    UBSettings::settings()->closing();

    UBSettings::settings()->appToolBarPositionedAtTop->set(mainWindow->toolBarArea(mainWindow->boardToolBar) == Qt::TopToolBarArea);

    quit();
}


void UBApplication::restart()
{
    // A small helper waits for this process to end, then opens the program
    // again: started at once, it would find this one still running.
    const qint64 pid = QCoreApplication::applicationPid();
    QString program = QCoreApplication::applicationFilePath();

    // An AppImage is opened by its file, not by the program inside it.
    if (qEnvironmentVariableIsSet("APPIMAGE"))
    {
        program = qEnvironmentVariable("APPIMAGE");
    }

#ifdef Q_OS_WIN
    const QString script = QString("try { Wait-Process -Id %1 -Timeout 120 -ErrorAction SilentlyContinue } catch {}; "
                                   "Start-Process -FilePath '%2'")
                               .arg(pid).arg(QDir::toNativeSeparators(program).replace("'", "''"));
    QProcess::startDetached("powershell.exe", { "-NoProfile", "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden",
                                                "-Command", script });
#else
    QString quoted = program;
    quoted.replace("'", "'\\''");
    const QString script = QString("while kill -0 %1 2>/dev/null; do sleep 0.3; done; exec '%2'").arg(pid).arg(quoted);
    QProcess::startDetached("/bin/sh", { "-c", script });
#endif

    mainWindow->actionQuit->trigger();
}

void UBApplication::showMessage(const QString& message, bool showSpinningWheel)
{
    if (applicationController)
        applicationController->showMessage(message, showSpinningWheel);
}


void UBApplication::setDisabled(bool disable)
{
    boardController->setDisabled(disable);
}


void UBApplication::decorateActionMenu(QAction* action)
{
#if (QT_VERSION >= QT_VERSION_CHECK(6, 0, 0))
    foreach(QObject* menuWidget,  action->associatedObjects())
#else
    foreach(QWidget* menuWidget,  action->associatedWidgets())
#endif
    {
        QToolButton *tb = qobject_cast<QToolButton*>(menuWidget);

        if (tb && !tb->menu())
        {
            tb->setObjectName("ubButtonMenu");
            tb->setPopupMode(QToolButton::InstantPopup);
            QMenu* menu = UBMainMenu::createApplicationMenu(mainWindow, mainWindow);

            tb->setMenu(menu);
        }
    }
}


void UBApplication::updateProtoActionsState()
{
    if (mainWindow)
    {
        mainWindow->actionMultiScreen->setVisible(true);
    }

    foreach(QMenu* protoMenu, mProtoMenus)
        protoMenu->setVisible(true);

}


void UBApplication::insertSpaceToToolbarBeforeAction(QToolBar* toolbar, QAction* action, int width)
{
    QWidget* spacer = new QWidget();

    if (width >= 0){
        QHBoxLayout *layout = new QHBoxLayout();
        layout->addSpacing(width);
        spacer->setLayout(layout);
    }
    else
        spacer->setSizePolicy(QSizePolicy::MinimumExpanding, QSizePolicy::Preferred);

    toolbar->insertWidget(action, spacer);
}


bool UBApplication::eventFilter(QObject *obj, QEvent *event)
{
    bool result = QObject::eventFilter(obj, event);

    if (event->type() == QEvent::FileOpen)
    {
        QFileOpenEvent *fileToOpenEvent = static_cast<QFileOpenEvent *>(event);

        UBPlatformUtils::setFrontProcess();

        if (applicationController)
        {
            if (!fileToOpenEvent->file().endsWith("ubx"))
                applicationController->importFile(fileToOpenEvent->file());
            else
                applicationController->showMessage(tr("Cannot open your UBX file directly. Please import it in Documents mode instead"), false);
        }
        else
        {
            //startup : progressdialog.exec() is called and fileOpenEvent is consumed too early
            // we store the file and will import it when the documents tree is ready

            UBApplication::fileToOpen = fileToOpenEvent->file();
            return true;
        }
    }

    else if (event->type() == QEvent::TabletLeaveProximity)
    {
        if (boardController && boardController->controlView())
            boardController->controlView()->forcedTabletRelease();
    }


    else if (event->type() == QEvent::ApplicationActivate)
    {
        boardController->controlView()->setMultiselection(false);

#if defined(Q_OS_OSX)
        if (bIsMinimized) {
            if (mainWindow->isHidden())
                mainWindow->show();
            bIsMinimized = false;
        }
#elif defined(Q_OS_LINUX) && !defined(Q_OS_ANDROID)
        if (bIsMinimized) {
            bIsMinimized = false;
            UBPlatformUtils::showFullScreen(mainWindow);
        }
#endif
    }

#ifdef Q_OS_ANDROID
    else if (event->type() == QEvent::Show)
    {
        if (QDialog *dlg = qobject_cast<QDialog *>(obj))
        {
            if (QScreen *screen = QGuiApplication::primaryScreen())
            {
                const QRect avail = screen->availableGeometry();
                if (!dlg->isFullScreen() && !dlg->isMaximized() && avail.isValid())
                {
                    if (dlg->width() > avail.width() - 32 || dlg->height() > avail.height() - 32)
                    {
                        dlg->setGeometry(avail);
                    }
                    else
                    {
                        dlg->move(avail.center() - QPoint(dlg->width() / 2, dlg->height() / 2));
                    }
                }
            }
            dlg->raise();
            dlg->activateWindow();
            dlg->update(dlg->rect());
        }
    }
    else if (event->type() == QEvent::UpdateRequest)
    {
        if (QWidget *w = qobject_cast<QWidget *>(obj))
        {
            if (w->isWindow() && w->isVisible() && !w->size().isEmpty())
            {
                // Work around QTBUG-97482: Qt 6 Android's raster backing store
                // mis-scales partial dirty regions when devicePixelRatio > 1,
                // leaving the upper/left portion of widgets stale until a full
                // window redraw occurs. Expanding the pending dirty region to
                // the full window rect right before QWidgetRepaintManager::sync()
                // guarantees every flush starts at (0, 0).
                w->update(w->rect());
            }
        }
    }
    else if (event->type() == QEvent::RequestSoftwareInputPanel)
    {
        if (UBPlatformUtils::hasPhysicalKeyboard())
        {
            event->accept();
            return true;
        }
    }
#endif
    else if (event->type() == QEvent::KeyPress)
    {
        QKeyEvent *keyEvent = static_cast<QKeyEvent *>(event);

#ifdef Q_OS_ANDROID
        if (keyEvent->key() == Qt::Key_Back)
        {
            if (QWidget* popup = QApplication::activePopupWidget())
            {
                popup->close();
                return true;
            }
            if (QWidget* modal = QApplication::activeModalWidget())
            {
                modal->close();
                return true;
            }
            // Forward as Escape so Reading Mode or active tools exit cleanly instead of closing the app.
            if (mainWindow)
            {
                QKeyEvent esc(QEvent::KeyPress, Qt::Key_Escape, Qt::NoModifier);
                QApplication::sendEvent(mainWindow, &esc);
                return true;
            }
        }
#endif

        // set snap action when pressing shift while snapping tool is active
        if (keyEvent->key() == Qt::Key_Shift && UBDrawingController::drawingController()->isSnappingTool())
        {
            mainWindow->actionSnap->setChecked(true);
        }
    }
    else if (event->type() == QEvent::KeyRelease)
    {
        // intercept key release events for shortcut handler
        QKeyEvent *keyEvent = static_cast<QKeyEvent *>(event);

        // unset snap action when releasing shift while snapping tool is active
        if (keyEvent->key() == Qt::Key_Shift && UBDrawingController::drawingController()->isSnappingTool())
        {
            mainWindow->actionSnap->setChecked(false);
        }

        return UBShortcutManager::shortcutManager()->handleKeyReleaseEvent(keyEvent)
                    || result;
    }

    return result;
}


void UBApplication::handleOpenMessage(quint32 instanceId, QByteArray message)
{
    Q_UNUSED(instanceId)

    QString filename = QString::fromUtf8(message);
    qDebug() << "received message" << filename;

    if (filename == UBSettings::appPingMessage)
    {
        qDebug() << "received ping";
        return;
    }

    qDebug() << "importing file" << filename;

    UBApplication::applicationController->importFile(filename);

    return;
}

void UBApplication::cleanup()
{
    if (applicationController) delete applicationController;
    if (boardController) delete boardController;
#ifndef UB_NO_WEBENGINE
    if (webController) delete webController;
#endif
    if (documentController) delete documentController;

    applicationController = NULL;
    boardController = NULL;
    webController = NULL;
    documentController = NULL;
}

QString UBApplication::urlFromHtml(QString html)
{
    QString _html;
    static const QRegularExpression comments("\\<![ \r\n\t]*(--([^\\-]|[\r\n]|-[^\\-])*--[ \r\n\t]*)\\>");
    QString url;
    QDomDocument domDoc;

    //    We remove all the comments & CRLF of this html
    _html = html.remove(comments);
    domDoc.setContent(_html.remove(QChar('\0')));
    QDomElement rootElem = domDoc.documentElement();

    //  QUICKFIX: Here we have to check rootElem. Sometimes it can be a <meta> tag
    //  In such a case we will not be able to retrieve the src value
    if(rootElem.tagName().toLower().contains("meta")){
        qDebug() << rootElem.firstChildElement().tagName();
        //  In that case we get the next element
        url = rootElem.firstChildElement().attribute("src");
    }else{
        url = rootElem.attribute("src");
    }

    return url;
}

bool UBApplication::isFromWeb(QString url)
{
    bool res = true;

    if( url.startsWith("openboardtool://") ||
        url.startsWith("file://") ||
        url.startsWith("/")){
        res = false;
    }

    return res;
}
