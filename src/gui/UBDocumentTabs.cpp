/*
 * Copyright (C) 2015-2026 Département de l'Instruction Publique (DIP-SEM)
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


#include "UBDocumentTabs.h"
#include "core/UBDiagnostics.h"

#include <algorithm>

#include <QAction>
#include <QApplication>
#include <QCoreApplication>
#include <QDesktopServices>
#include <QDir>
#include <QFileInfo>
#include <QHBoxLayout>
#include <QMenu>
#include <QMessageBox>
#include <QTabBar>
#include <QToolButton>
#include <QUndoStack>
#include <QUrl>

#include "board/UBBoardController.h"
#include "board/UBBoardSaver.h"
#include "core/UBApplication.h"
#include "core/UBApplicationController.h"
#include "core/UBOpenedFiles.h"
#include "core/UBPersistenceManager.h"
#include "core/UBSettings.h"
#include "document/UBDocumentController.h"
#include "document/UBDocumentProxy.h"
#include "domain/UBGraphicsScene.h"
#include "gui/UBTheme.h"

static const QString sRunningKey = QStringLiteral("App/LibertyBoardRunning");
static const QString sSessionKey = QStringLiteral("App/LibertyBoardSession");
static const QString sActiveKey = QStringLiteral("App/LibertyBoardSessionActive");

UBDocumentTabs::UBDocumentTabs(QWidget* parent)
    : QWidget(parent)
    , mSaver(new UBBoardSaver(this))
{
    setObjectName("documentTabs");
    setStyleSheet(UBTheme::style(
        "#documentTabs { background: #20242b; }"
        "QTabBar::tab { background: #323842; color: #d8d8d8; padding: 3px 10px 5px 10px; margin-right: 2px; margin-top: 2px; margin-bottom: 0px;"
        " border-top-left-radius: 4px; border-top-right-radius: 4px; min-width: 120px; max-width: 320px; }"
        "QTabBar::tab:selected { background: #f6d77a; color: #111111; }"
        "QTabBar::tab:hover:!selected { background: #444b57; }"
        "QToolButton { color: #f0f0f0; background: transparent; border: none; font-size: 15px; padding: 0 8px; }"
        "QToolButton:hover { background: #444b57; }"));

    mTabBar = new QTabBar(this);
    mTabBar->setTabsClosable(true);
    mTabBar->setExpanding(false);
    mTabBar->setElideMode(Qt::ElideMiddle);
    mTabBar->setDocumentMode(true);
    mTabBar->setDrawBase(false);
    // A tab is dragged to put the documents in another order.
    mTabBar->setMovable(true);
    // As high as the tabs, with room under their names and little above them.
    setFixedHeight(25);

    auto newButton = new QToolButton(this);
    newButton->setText("+");
    newButton->setToolTip(tr("New board"));
    newButton->setFixedSize(26, 22);

    auto layout = new QHBoxLayout(this);
    layout->setContentsMargins(4, 0, 4, 0);
    layout->setSpacing(2);
    layout->addWidget(mTabBar, 0, Qt::AlignTop);
    layout->addWidget(newButton);
    layout->addStretch(1);

    mTabBar->setContextMenuPolicy(Qt::CustomContextMenu);
    connect(mTabBar, &QWidget::customContextMenuRequested, this, [this](const QPoint& pos) {
        const int index = mTabBar->tabAt(pos);
        if (index < 0 || index >= mDocuments.size())
        {
            return;
        }

        const QString file = mDocuments.at(index).documentFile;
        QMenu menu(this);
        QAction* location = menu.addAction(tr("Open file location"));
        location->setEnabled(!file.isEmpty() && QFileInfo(file).absoluteDir().exists());
        if (menu.exec(mTabBar->mapToGlobal(pos)) == location)
        {
            QDesktopServices::openUrl(QUrl::fromLocalFile(QFileInfo(file).absolutePath()));
        }
    });

    connect(mTabBar, &QTabBar::tabBarClicked, this, &UBDocumentTabs::onTabClicked);
    connect(mTabBar, &QTabBar::tabCloseRequested, this, &UBDocumentTabs::closeTab);
    connect(mTabBar, &QTabBar::tabMoved, this, &UBDocumentTabs::onTabMoved);
    connect(newButton, &QToolButton::clicked, this, &UBDocumentTabs::newDocument);
    connect(UBApplication::boardController, &UBBoardController::activeSceneChanged, this, &UBDocumentTabs::onActiveSceneChanged);
    connect(UBApplication::applicationController, &UBApplicationController::fileImported, this, &UBDocumentTabs::onFileImported);

    if (UBApplication::undoStack)
    {
        connect(UBApplication::undoStack.data(), &QUndoStack::indexChanged, this, &UBDocumentTabs::onUndoStackChanged);
    }

    // Set while Master Board runs: still set at the next start, it stopped without closing.
    UBSettings* settings = UBSettings::settings();
    mStoppedUnexpectedly = settings->value(sRunningKey, false).toBool();
    settings->setValue(sRunningKey, true);
    settings->save();
    connect(qApp, &QCoreApplication::aboutToQuit, this, []() {
        UBSettings::settings()->setValue(sRunningKey, false);
        UBSettings::settings()->save();
    });
    connect(this, &UBDocumentTabs::countChanged, this, &UBDocumentTabs::saveSession);

    onActiveSceneChanged();
}

int UBDocumentTabs::count() const
{
    return mDocuments.size();
}

QList<std::shared_ptr<UBDocumentProxy>> UBDocumentTabs::documents() const
{
    QList<std::shared_ptr<UBDocumentProxy>> list;

    for (const OpenDocument& open : mDocuments)
    {
        list << open.document;
    }

    return list;
}

QString UBDocumentTabs::nameOf(const std::shared_ptr<UBDocumentProxy>& document) const
{
    const int index = indexOf(document);
    return index >= 0 ? mTabBar->tabText(index) : QString();
}

int UBDocumentTabs::pageOf(const std::shared_ptr<UBDocumentProxy>& document) const
{
    const int index = indexOf(document);
    return index >= 0 ? mDocuments.at(index).page : 0;
}

void UBDocumentTabs::addDocument(const std::shared_ptr<UBDocumentProxy>& document, int page)
{
    if (!document || indexOf(document) >= 0)
    {
        return;
    }

    OpenDocument open{ document };
    open.page = page;
    mDocuments.append(open);
    mTabBar->addTab(QString());
    updateTabText(mDocuments.size() - 1);
    mTabBar->setCurrentIndex(currentIndex());
    emit countChanged(count());
}

bool UBDocumentTabs::closeDocument(const std::shared_ptr<UBDocumentProxy>& document)
{
    const int index = indexOf(document);

    if (index < 0)
    {
        return true;
    }

    closeTab(index);
    return indexOf(document) < 0;
}

void UBDocumentTabs::setShowHandler(std::function<bool(const std::shared_ptr<UBDocumentProxy>&)> handler)
{
    mShowHandler = handler;
}

void UBDocumentTabs::openFile(const QString& filePath)
{
    const QString absolute = QFileInfo(filePath).absoluteFilePath();

    for (int i = 0; i < mDocuments.size(); ++i)
    {
        const QString& openFile = mDocuments.at(i).documentFile;

        if (!openFile.isEmpty() && QFileInfo(openFile) == QFileInfo(absolute))
        {
            showDocument(i);
            return;
        }
    }

    UBApplication::applicationController->importFile(absolute);
}

bool UBDocumentTabs::saveCurrent()
{
    const QString filename = fileOfCurrentDocument();

    if (filename.isEmpty())
    {
        if (UBBoardSaver::isFromPdf())
        {
            return saveCurrentAs();
        }

        const QString savedFile = mSaver->saveEditableAs(window());

        if (savedFile.isEmpty())
        {
            return false;
        }

        rememberSavedFile(savedFile);
        return true;
    }

    if (!mSaver->saveTo(filename))
    {
        QMessageBox::warning(window(), tr("Save"),
                             tr("%1 could not be saved. Check that it is not open in another program.")
                                 .arg(QDir::toNativeSeparators(filename)));
        return false;
    }

    rememberSavedFile(filename);
    return true;
}

bool UBDocumentTabs::saveCurrentAs()
{
    const QString filename = mSaver->saveAs(window(), fileOfCurrentDocument());

    if (filename.isEmpty())
    {
        return false;
    }

    rememberSavedFile(filename);
    return true;
}

void UBDocumentTabs::newDocument()
{
    std::shared_ptr<UBDocumentProxy> blank = UBPersistenceManager::persistenceManager()->createNewDocument();

    if (!blank)
    {
        return;
    }

    UBApplication::boardController->persistViewPositionOnCurrentScene();
    UBApplication::boardController->persistCurrentScene(false, true);
    UBApplication::boardController->setActiveDocumentScene(blank);
    UBApplication::applicationController->showBoard();
}

void UBDocumentTabs::closeCurrent()
{
    closeTab(currentIndex());
}

int UBDocumentTabs::indexOf(const std::shared_ptr<UBDocumentProxy>& document) const
{
    for (int i = 0; i < mDocuments.size(); ++i)
    {
        if (mDocuments.at(i).document == document)
        {
            return i;
        }
    }

    return -1;
}

int UBDocumentTabs::currentIndex() const
{
    return indexOf(UBApplication::boardController->selectedDocument());
}

QString UBDocumentTabs::fileOfCurrentDocument() const
{
    const int index = currentIndex();
    return index >= 0 ? mDocuments.at(index).documentFile : QString();
}

void UBDocumentTabs::rememberSavedFile(const QString& filename)
{
    const int index = currentIndex();

    if (index < 0)
    {
        return;
    }

    OpenDocument& open = mDocuments[index];
    const QString suffix = QFileInfo(filename).suffix().toLower();
    const bool isEditableDocument = (suffix == QLatin1String("ubz"))
                                    || (suffix == QLatin1String("pdf") && UBBoardSaver::isFromPdf());

    // Exporting a board to PNG, JPEG or PDF keeps the tab linked to its editable .ubz file.
    if (isEditableDocument)
    {
        open.documentFile = filename;

        // Opening the saved file again shows this document, ready to keep editing.
        UBOpenedFiles::remember(filename, open.document);
        open.modified = false;
        updateTabText(index);
        saveSession();
    }

    emit saved();
}

void UBDocumentTabs::showDocument(int index)
{
    if (index < 0 || index >= mDocuments.size())
    {
        return;
    }

    const OpenDocument& open = mDocuments.at(index);
    UBBoardController* board = UBApplication::boardController;

    if (open.document == board->selectedDocument())
    {
        mTabBar->setCurrentIndex(index);
        return;
    }

    // Removed meanwhile, for example replaced by a new import of the same name.
    if (!QDir(open.document->persistencePath()).exists())
    {
        mDocuments.removeAt(index);
        mTabBar->removeTab(index);
        mTabBar->setCurrentIndex(currentIndex());
        emit countChanged(count());
        return;
    }

    mSwitching = true;
    board->persistViewPositionOnCurrentScene();
    board->persistCurrentScene(false, true);
    board->setActiveDocumentScene(open.document, qBound(0, open.page, open.document->pageCount() - 1));
    mSwitching = false;
    mTabBar->setCurrentIndex(index);
}

void UBDocumentTabs::closeTab(int index)
{
    if (index < 0 || index >= mDocuments.size())
    {
        return;
    }

    emit documentClosing(mDocuments.at(index).document);

    if (index >= mDocuments.size() || !confirmClose(index))
    {
        return;
    }

    const bool closingCurrent = index == currentIndex();

    if (mDocuments.size() == 1)
    {
        // The board is never empty: a new blank board takes the place of the last tab.
        newDocument();
        index = indexOf(mDocuments.at(0).document);
    }
    else if (closingCurrent)
    {
        showDocument(index + 1 < mDocuments.size() ? index + 1 : index - 1);
    }

    if (index >= 0 && index < mDocuments.size())
    {
        UBApplication::boardController->persistCurrentScene(false, true);
        mDocuments.removeAt(index);
        mTabBar->removeTab(index);
    }

    mTabBar->setCurrentIndex(currentIndex());
    emit countChanged(count());
}

bool UBDocumentTabs::confirmClose(int index)
{
    if (!mDocuments.at(index).modified)
    {
        return true;
    }

    // The question is about the document of the tab, shown while asking.
    showDocument(index);

    const QString question = UBBoardSaver::isFromPdf()
                                 ? tr("Save the changes to the PDF before closing?")
                                 : tr("Save the board as an editable document (.ubz) before closing?");
    const auto answer = QMessageBox::question(window(), tr("Close document"), question,
                                              QMessageBox::Save | QMessageBox::Discard | QMessageBox::Cancel,
                                              QMessageBox::Save);

    if (answer == QMessageBox::Cancel)
    {
        return false;
    }

    return answer == QMessageBox::Discard || saveCurrent();
}

void UBDocumentTabs::updateTabText(int index)
{
    const OpenDocument& open = mDocuments.at(index);
    QString name = open.documentFile.isEmpty() ? open.document->name() : QFileInfo(open.documentFile).completeBaseName();

    mTabBar->setTabText(index, open.modified ? name + QStringLiteral(" \u2022") : name);
    mTabBar->setTabToolTip(index, open.documentFile.isEmpty() ? name : QDir::toNativeSeparators(open.documentFile));
}

void UBDocumentTabs::onActiveSceneChanged()
{
    UBBoardController* board = UBApplication::boardController;
    std::shared_ptr<UBDocumentProxy> document = board ? board->selectedDocument() : nullptr;

    if (!document)
    {
        return;
    }

    int index = indexOf(document);

    if (index < 0)
    {
        mDocuments.append(OpenDocument{ document });
        index = mDocuments.size() - 1;
        mTabBar->addTab(QString());
        updateTabText(index);
        emit countChanged(count());
    }

    mDocuments[index].page = board->activeSceneIndex();
    mTabBar->setCurrentIndex(index);
    saveSession();
}

void UBDocumentTabs::onFileImported(std::shared_ptr<UBDocumentProxy> document, const QString& filePath)
{
    const int index = indexOf(document);
    const QString suffix = QFileInfo(filePath).suffix().toLower();

    if (index >= 0 && (suffix == QLatin1String("pdf") || suffix == QLatin1String("ubz")))
    {
        mDocuments[index].documentFile = filePath;
        updateTabText(index);
    }

    // The blank board shown before the file was opened has no use any more.
    for (int i = mDocuments.size() - 1; i >= 0; --i)
    {
        if (mDocuments.at(i).document != document && isBlank(mDocuments.at(i)))
        {
            mDocuments.removeAt(i);
            mTabBar->removeTab(i);
        }
    }

    mTabBar->setCurrentIndex(currentIndex());
    emit countChanged(count());
}

bool UBDocumentTabs::isBlank(const OpenDocument& open) const
{
    if (open.modified || !open.documentFile.isEmpty() || open.document->pageCount() != 1)
    {
        return false;
    }

    std::shared_ptr<UBGraphicsScene> page = UBPersistenceManager::persistenceManager()->loadDocumentScene(open.document, 0);
    return page && page->isEmpty();
}

void UBDocumentTabs::onTabMoved(int from, int to)
{
    // The documents keep the order of their tabs.
    mDocuments.move(from, to);
    saveSession();
}

void UBDocumentTabs::onTabClicked(int index)
{
    if (QApplication::mouseButtons().testFlag(Qt::RightButton))
    {
        return;
    }

    if (index >= 0 && index < mDocuments.size() && mShowHandler && mShowHandler(mDocuments.at(index).document))
    {
        mTabBar->setCurrentIndex(currentIndex());
        return;
    }

    showDocument(index);
}

void UBDocumentTabs::onUndoStackChanged()
{
    // Each change the user makes goes through the undo stack; switching
    // documents clears it.
    if (mSwitching || !UBApplication::undoStack || UBApplication::undoStack->count() == 0)
    {
        return;
    }

    const int index = currentIndex();

    if (index >= 0 && !mDocuments.at(index).modified)
    {
        mDocuments[index].modified = true;
        updateTabText(index);
    }
}

void UBDocumentTabs::saveSession() const
{
    // Until the tabs of the last session are opened again (or not), they are
    // kept: the document shown at the start would take their place.
    if (!mSessionRestored)
    {
        return;
    }

    QStringList session;

    for (const OpenDocument& open : mDocuments)
    {
        session << QStringList{ open.document->documentFolderName(), open.documentFile, QString::number(open.page) }.join('\n');
    }

    // Written at once: it is needed after a stop, when nothing else is written.
    UBSettings::settings()->setValue(sSessionKey, session);

    // The tab shown, to show it again.
    const int index = currentIndex();
    UBSettings::settings()->setValue(sActiveKey, index >= 0 ? mDocuments.at(index).document->documentFolderName() : QString());
    UBSettings::settings()->save();
}

void UBDocumentTabs::offerRecovery()
{
    const bool stoppedUnexpectedly = mStoppedUnexpectedly;
    mStoppedUnexpectedly = false;
    mSessionRestored = true;

    const QStringList session = UBSettings::settings()->value(sSessionKey).toStringList();
    const QString active = UBSettings::settings()->value(sActiveKey).toString();
    QList<QStringList> documents;
    UBDocumentTreeModel* library = UBPersistenceManager::persistenceManager()->mDocumentTreeStructureModel;

    for (const QString& entry : session)
    {
        const QStringList fields = entry.split('\n');

        if (fields.size() == 3 && library->findDocumentByFolderName(fields.at(0)))
        {
            documents << fields;
        }
    }

    // After a normal close, several tabs are opened again by themselves, to go
    // on where the work was left; one alone is not: Master Board starts anew.
    // After a stop without closing, Master Board asks.
    bool reopen = false;

    if (stoppedUnexpectedly && !documents.isEmpty())
    {
        reopen = QMessageBox::question(window(), tr("Recover documents"),
                     tr("Master Board stopped without closing. Open again the %1 documents that were open?").arg(documents.size()))
                 == QMessageBox::Yes;
    }
    else if (!stoppedUnexpectedly && documents.size() >= 2)
    {
        reopen = true;
    }

    if (reopen)
    {
        QStringList shown;
        const std::shared_ptr<UBDocumentProxy> startDocument = UBApplication::boardController->selectedDocument();

        for (const QStringList& fields : std::as_const(documents))
        {
            std::shared_ptr<UBDocumentProxy> document = library->findDocumentByFolderName(fields.at(0));
            UBApplication::boardController->persistCurrentScene(false, true);
            UBApplication::boardController->setActiveDocumentScene(document, qBound(0, fields.at(2).toInt(), document->pageCount() - 1));

            const int index = indexOf(document);

            if (index >= 0 && !fields.at(1).isEmpty())
            {
                mDocuments[index].documentFile = fields.at(1);
                updateTabText(index);
            }

            if (fields.at(0) == active)
            {
                shown = fields;
            }
        }

        // The tab that was shown, at its page.
        if (!shown.isEmpty())
        {
            std::shared_ptr<UBDocumentProxy> document = library->findDocumentByFolderName(shown.at(0));
            UBApplication::boardController->persistCurrentScene(false, true);
            UBApplication::boardController->setActiveDocumentScene(document, qBound(0, shown.at(2).toInt(), document->pageCount() - 1));
        }

        // The blank board made at the start is not kept beside them.
        const int startIndex = indexOf(startDocument);
        const bool inSession = std::any_of(documents.cbegin(), documents.cend(), [&startDocument](const QStringList& fields) {
            return startDocument && fields.at(0) == startDocument->documentFolderName();
        });

        if (startIndex >= 0 && !inSession && mDocuments.size() > 1 && isBlank(mDocuments.at(startIndex)))
        {
            closeTab(startIndex);
        }

        UBApplication::applicationController->showBoard();
    }

    saveSession();

    // Then, one window after the other, the diagnostic log of a close, when it is on.
    UBDiagnostics::offerReport();
}
