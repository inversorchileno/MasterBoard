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


#include "UBBoardSaver.h"

#include <QFile>
#include <QFileDialog>
#include <QFileInfo>
#include <QImage>
#include <QPainter>
#include <QRegularExpression>
#include <QStandardPaths>

#include "adaptors/UBExportDocument.h"
#include "adaptors/UBExportFullPDF.h"
#include "board/UBBoardController.h"
#include "core/UB.h"
#include "core/UBApplication.h"
#include "core/UBPersistenceManager.h"
#include "core/UBSettings.h"
#include "document/UBDocumentProxy.h"
#include "domain/UBGraphicsScene.h"
#include "gui/UBMainWindow.h"

static const QString sLastFolderKey = QStringLiteral("App/LibertyBoardLastSaveFolder");

static QString cleanBaseName(const QString& name)
{
    QString clean = name;
    clean.replace(QRegularExpression("[\\\\/:*?\"<>|]"), "_");
    return clean;
}

UBBoardSaver::UBBoardSaver(QObject* parent)
    : QObject(parent)
{
}

bool UBBoardSaver::isFromPdf()
{
    UBBoardController* board = UBApplication::boardController;
    std::shared_ptr<UBGraphicsScene> scene = board ? board->activeScene() : nullptr;

    if (!scene)
    {
        return false;
    }

    for (QGraphicsItem* item : scene->items())
    {
        if (item->type() == UBGraphicsItemType::PDFItemType)
        {
            return true;
        }
    }

    return false;
}

bool UBBoardSaver::saveTo(const QString& filename)
{
    UBBoardController* board = UBApplication::boardController;

    if (!board || !board->selectedDocument() || !board->activeScene())
    {
        return false;
    }

    // What the user wrote last must be in the document before it is exported.
    board->persistCurrentScene(false, true);

    // Written beside the file first (or in cache for Android content:// URIs),
    // so that a failure leaves the original file untouched.
    const bool isContentUri = filename.startsWith(QLatin1String("content://"));
    const QFileInfo target(filename);
    QString suffix = target.suffix().toLower();
    if (suffix.isEmpty() && isContentUri)
    {
        suffix = isFromPdf() ? QStringLiteral("pdf") : QStringLiteral("ubz");
    }

    QString partial;
    if (isContentUri)
    {
        const QString cacheDir = QStandardPaths::writableLocation(QStandardPaths::CacheLocation);
        QDir().mkpath(cacheDir);
        partial = cacheDir + QStringLiteral("/masterboard_saving.") + suffix;
    }
    else
    {
        partial = target.path() + "/" + target.completeBaseName() + ".saving." + target.suffix();
    }
    QFile::remove(partial);

    bool written = false;

    if (suffix == "ubz")
    {
        // Keep the document title aligned with the saved .ubz filename when reopened elsewhere.
        if (!isContentUri && !target.completeBaseName().isEmpty())
        {
            board->selectedDocument()->setMetaData(UBSettings::documentName, target.completeBaseName());
            UBPersistenceManager::persistenceManager()->persistDocumentMetadata(board->selectedDocument());
        }
        written = saveAsUbz(partial);
    }
    else if (suffix == "png")
    {
        written = saveAsImage(partial, "PNG");
    }
    else if (suffix == "jpg" || suffix == "jpeg")
    {
        written = saveAsImage(partial, "JPEG");
    }
    else
    {
        written = saveAsPdf(partial);
    }

    if (!written)
    {
        QFile::remove(partial);
        return false;
    }

    if (isContentUri)
    {
        QFile src(partial);
        QFile dst(filename);
        bool copied = false;
        if (src.open(QIODevice::ReadOnly) && dst.open(QIODevice::WriteOnly | QIODevice::Truncate))
        {
            const QByteArray data = src.readAll();
            copied = (dst.write(data) == data.size()) && dst.flush();
        }
        src.close();
        dst.close();
        QFile::remove(partial);
        return copied;
    }

    if (QFile::exists(filename) && !QFile::remove(filename))
    {
        // For example a PDF still open in another program.
        QFile::remove(partial);
        return false;
    }

    return QFile::rename(partial, filename);
}

QString UBBoardSaver::saveEditableAs(QWidget* dialogParent, const QString& suggestedFile)
{
    UBBoardController* board = UBApplication::boardController;
    std::shared_ptr<UBDocumentProxy> document = board ? board->selectedDocument() : nullptr;

    if (!document)
    {
        return QString();
    }

    const QString ubzFilter = tr("Master Board editable document (*.ubz)");
    QString suggested = suggestedFile;

    if (suggested.isEmpty())
    {
        const QString folder = UBSettings::settings()->value(sLastFolderKey,
            QStandardPaths::writableLocation(QStandardPaths::DocumentsLocation)).toString();
        suggested = folder + "/" + cleanBaseName(document->name()) + ".ubz";
    }

    QString selectedFilter = ubzFilter;
    QString filename = QFileDialog::getSaveFileName(dialogParent, tr("Save"), suggested,
                                                    ubzFilter, &selectedFilter);

    if (filename.isEmpty())
    {
        return QString();
    }

    UBSettings::settings()->setValue(sLastFolderKey, QFileInfo(filename).absolutePath());

    if (QFileInfo(filename).suffix().isEmpty())
    {
        filename += QStringLiteral(".ubz");
    }

    if (!saveTo(filename))
    {
        UBApplication::mainWindow->warning(tr("Save"), tr("The file could not be saved. Check that the folder can be written."));
        return QString();
    }

    return filename;
}

QString UBBoardSaver::saveAs(QWidget* dialogParent, const QString& suggestedFile)
{
    UBBoardController* board = UBApplication::boardController;
    std::shared_ptr<UBDocumentProxy> document = board ? board->selectedDocument() : nullptr;

    if (!document)
    {
        return QString();
    }

    const QString ubzFilter = tr("Master Board editable document (*.ubz)");
    const QString pdfFilter = tr("PDF with annotations (*.pdf)");
    const QString pngFilter = tr("PNG image of the current page (*.png)");
    const QString jpegFilter = tr("JPEG image of the current page (*.jpg *.jpeg)");

    const bool fromPdf = isFromPdf();
    const QStringList filters = fromPdf ? QStringList{ pdfFilter, pngFilter, jpegFilter, ubzFilter }
                                        : QStringList{ pngFilter, jpegFilter, pdfFilter, ubzFilter };

    QString suggested = suggestedFile;

    if (suggested.isEmpty())
    {
        const QString folder = UBSettings::settings()->value(sLastFolderKey,
            QStandardPaths::writableLocation(QStandardPaths::DocumentsLocation)).toString();
        QString name = cleanBaseName(document->name());

        if (!fromPdf)
        {
            name += QString(" - %1").arg(board->activeSceneIndex() + 1);
        }

        suggested = folder + "/" + name + (fromPdf ? ".pdf" : ".png");
    }
    else if (!fromPdf && QFileInfo(suggested).suffix().compare("ubz", Qt::CaseInsensitive) == 0)
    {
        // Save As from an editable board defaults to exporting a popular format beside it.
        const QFileInfo info(suggested);
        suggested = info.path() + "/" + info.completeBaseName() + ".png";
    }

    QString selectedFilter = filters.first();
    const QString suggestedSuffix = QFileInfo(suggested).suffix().toLower();

    if (suggestedSuffix == "ubz")
    {
        selectedFilter = ubzFilter;
    }
    else if (suggestedSuffix == "pdf")
    {
        selectedFilter = pdfFilter;
    }
    else if (suggestedSuffix == "jpg" || suggestedSuffix == "jpeg")
    {
        selectedFilter = jpegFilter;
    }
    else if (suggestedSuffix == "png")
    {
        selectedFilter = pngFilter;
    }

    QString filename = QFileDialog::getSaveFileName(dialogParent, tr("Save as"), suggested,
                                                    filters.join(";;"), &selectedFilter);

    if (filename.isEmpty())
    {
        return QString();
    }

    UBSettings::settings()->setValue(sLastFolderKey, QFileInfo(filename).absolutePath());

    if (QFileInfo(filename).suffix().isEmpty())
    {
        if (selectedFilter == ubzFilter)
        {
            filename += QStringLiteral(".ubz");
        }
        else if (selectedFilter == pngFilter)
        {
            filename += QStringLiteral(".png");
        }
        else if (selectedFilter == jpegFilter)
        {
            filename += QStringLiteral(".jpg");
        }
        else
        {
            filename += QStringLiteral(".pdf");
        }
    }

    if (!saveTo(filename))
    {
        UBApplication::mainWindow->warning(tr("Save"), tr("The file could not be saved. Check that the folder can be written."));
        return QString();
    }

    return filename;
}

bool UBBoardSaver::saveAsUbz(const QString& filename)
{
    UBExportDocument exporter;
    exporter.setVerbose(false);
    return exporter.persistsDocument(UBApplication::boardController->selectedDocument(), filename);
}

bool UBBoardSaver::saveAsPdf(const QString& filename)
{
    UBExportFullPDF exporter;
    exporter.setVerbose(false);
    return exporter.persistsDocument(UBApplication::boardController->selectedDocument(), filename);
}

bool UBBoardSaver::saveAsImage(const QString& filename, const char* format)
{
    std::shared_ptr<UBGraphicsScene> scene = UBApplication::boardController->activeScene();
    const QRectF pageRect = scene->normalizedSceneRect();

    // Twice the size of the page, sharp enough to print or zoom.
    QImage image((pageRect.size() * 2).toSize(), QImage::Format_ARGB32_Premultiplied);
    image.fill(Qt::white);

    {
        QPainter painter(&image);
        painter.setRenderHints(QPainter::Antialiasing | QPainter::SmoothPixmapTransform);

        // Without the selection frames and other helpers of the screen.
        scene->setRenderingContext(UBGraphicsScene::NonScreen);
        scene->render(&painter, QRectF(image.rect()), pageRect);
        scene->setRenderingContext(UBGraphicsScene::Screen);
    }

    // The default compression for PNG, a good quality for JPEG.
    return image.save(filename, format, qstrcmp(format, "JPEG") == 0 ? 92 : -1);
}
