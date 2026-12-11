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

#include "UBAndroidStartScreen.h"

#include <algorithm>

#include <QDateTime>
#include <QDir>
#include <QFileInfo>
#include <QFrame>
#include <QGridLayout>
#include <QHBoxLayout>
#include <QImage>
#include <QLabel>
#include <QLineEdit>
#include <QPainter>
#include <QPixmap>
#include <QPushButton>
#include <QScreen>
#include <QScrollArea>
#include <QScroller>
#include <QSet>
#include <QStandardPaths>
#include <QVBoxLayout>

#include "quazip.h"
#include "quazipfile.h"

#include "core/UBOpenedFiles.h"

namespace
{
    struct ProjectEntry
    {
        QString filePath;
        QString name;
        QDateTime lastModified;
    };

    QPixmap extractUbzThumbnail(const QString& ubzPath, const QSize& targetSize)
    {
        QuaZip zip(ubzPath);
        if (zip.open(QuaZip::mdUnzip))
        {
            QString thumbEntry;
            for (bool more = zip.goToFirstFile(); more; more = zip.goToNextFile())
            {
                const QString name = zip.getCurrentFileName();
                if (name.endsWith(QLatin1String(".thumbnail.jpg"), Qt::CaseInsensitive)
                    || name.endsWith(QLatin1String(".thumbnail.png"), Qt::CaseInsensitive))
                {
                    if (thumbEntry.isEmpty() || name < thumbEntry)
                    {
                        thumbEntry = name;
                    }
                }
            }

            if (!thumbEntry.isEmpty() && zip.setCurrentFile(thumbEntry))
            {
                QuaZipFile zf(&zip);
                if (zf.open(QIODevice::ReadOnly))
                {
                    QImage img;
                    img.loadFromData(zf.readAll());
                    zf.close();
                    if (!img.isNull())
                    {
                        return QPixmap::fromImage(img).scaled(targetSize, Qt::KeepAspectRatio, Qt::SmoothTransformation);
                    }
                }
            }
            zip.close();
        }

        // Clean whiteboard placeholder when a project has no saved thumbnail yet.
        QPixmap placeholder(targetSize);
        placeholder.fill(QColor("#ffffff"));
        QPainter p(&placeholder);
        p.setPen(QColor("#e5e9f0"));
        for (int x = 20; x < targetSize.width(); x += 20)
        {
            p.drawLine(x, 0, x, targetSize.height());
        }
        for (int y = 20; y < targetSize.height(); y += 20)
        {
            p.drawLine(0, y, targetSize.width(), y);
        }
        return placeholder;
    }

    QList<ProjectEntry> collectRecentBoardProjects()
    {
        QList<ProjectEntry> entries;
        QSet<QString> seen;

        auto addCandidate = [&](const QString& path) {
            if (!path.endsWith(QLatin1String(".ubz"), Qt::CaseInsensitive))
            {
                return;
            }
            const QFileInfo info(path);
            if (!info.exists() || !info.isFile())
            {
                return;
            }
            const QString canonical = info.canonicalFilePath();
            if (seen.contains(canonical))
            {
                return;
            }
            seen.insert(canonical);
            entries.append({ canonical, info.completeBaseName(), info.lastModified() });
        };

        for (const QString& recent : UBOpenedFiles::recentFiles())
        {
            addCandidate(recent);
        }

        const QDir dir(UBAndroidStartScreen::projectsDirectory());
        if (dir.exists())
        {
            const QFileInfoList files = dir.entryInfoList({ QStringLiteral("*.ubz") }, QDir::Files, QDir::Time);
            for (const QFileInfo& info : files)
            {
                addCandidate(info.absoluteFilePath());
            }
        }

        std::sort(entries.begin(), entries.end(), [](const ProjectEntry& a, const ProjectEntry& b) {
            return a.lastModified > b.lastModified;
        });

        if (entries.size() > 10)
        {
            entries.resize(10);
        }

        return entries;
    }
}

QString UBAndroidStartScreen::projectsDirectory()
{
    return QStandardPaths::writableLocation(QStandardPaths::DocumentsLocation) + QStringLiteral("/MasterBoard");
}

UBAndroidStartScreen::UBAndroidStartScreen(QWidget* parent)
    : QDialog(parent, Qt::FramelessWindowHint | Qt::Dialog)
{
    setWindowTitle(QStringLiteral("Master Board"));
    setModal(true);
    setStyleSheet(
        "QDialog { background: #1a1f28; }"
        "QLabel#hubTitle { color: #ffffff; font-size: 24px; font-weight: 700; }"
        "QLabel#hubSubtitle { color: #9aa6b8; font-size: 14px; }"
        "QLabel#sectionHeader { color: #dce3ee; font-size: 16px; font-weight: 600; }"
        "QFrame#actionCard { background: #242b37; border: 1px solid #353f50; border-radius: 14px; }"
        "QLineEdit#projectNameInput { background: #161b23; color: #ffffff; border: 1px solid #414d62;"
        " border-radius: 9px; padding: 10px 12px; font-size: 15px; }"
        "QLineEdit#projectNameInput:focus { border-color: #4f86f7; }"
        "QPushButton#primaryBtn { background: #2f66c8; color: #ffffff; border: none; border-radius: 10px;"
        " padding: 11px 20px; font-size: 15px; font-weight: 600; }"
        "QPushButton#primaryBtn:pressed { background: #2552a3; }"
        "QPushButton#pdfBtn { background: #2d3748; color: #ffffff; border: 1px solid #4a576d; border-radius: 14px;"
        " padding: 16px 24px; font-size: 16px; font-weight: 600; }"
        "QPushButton#pdfBtn:pressed { background: #3b485e; }"
        "QFrame[projectCard='true'] { background: #242b37; border: 1px solid #353f50; border-radius: 12px; }"
        "QPushButton[cardOverlay='true'] { background: transparent; border: none; border-radius: 12px; }"
        "QPushButton[cardOverlay='true']:pressed { background: rgba(79, 134, 247, 55); }");

    auto root = new QVBoxLayout(this);
    root->setContentsMargins(28, 22, 28, 20);
    root->setSpacing(18);

    // Header row
    auto header = new QHBoxLayout();
    auto logo = new QLabel(this);
    logo->setPixmap(QPixmap(":/images/OpenBoard.png").scaled(44, 44, Qt::KeepAspectRatio, Qt::SmoothTransformation));
    header->addWidget(logo);
    header->addSpacing(12);

    auto titleBox = new QVBoxLayout();
    titleBox->setSpacing(2);
    auto title = new QLabel(QStringLiteral("Master Board"), this);
    title->setObjectName("hubTitle");
    auto subtitle = new QLabel(tr("Choose a recent project, create a new board, or open a PDF"), this);
    subtitle->setObjectName("hubSubtitle");
    titleBox->addWidget(title);
    titleBox->addWidget(subtitle);
    header->addLayout(titleBox, 1);
    root->addLayout(header);

    // Top row: New project card + Open PDF button
    auto topActions = new QHBoxLayout();
    topActions->setSpacing(14);

    auto newCard = new QFrame(this);
    newCard->setObjectName("actionCard");
    auto newLayout = new QHBoxLayout(newCard);
    newLayout->setContentsMargins(16, 14, 16, 14);
    newLayout->setSpacing(10);

    auto newLabel = new QLabel(tr("New project:"), newCard);
    newLabel->setStyleSheet("color: #dce3ee; font-size: 15px; font-weight: 600;");
    mNameEdit = new QLineEdit(newCard);
    mNameEdit->setObjectName("projectNameInput");
    mNameEdit->setPlaceholderText(tr("Project name"));
    mNameEdit->setText(tr("Project") + " " + QDateTime::currentDateTime().toString("yyyy-MM-dd HH-mm"));

    auto createBtn = new QPushButton(tr("Create"), newCard);
    createBtn->setObjectName("primaryBtn");
    createBtn->setDefault(true);
    connect(createBtn, &QPushButton::clicked, this, &UBAndroidStartScreen::onCreateProject);
    connect(mNameEdit, &QLineEdit::returnPressed, this, &UBAndroidStartScreen::onCreateProject);

    newLayout->addWidget(newLabel);
    newLayout->addWidget(mNameEdit, 1);
    newLayout->addWidget(createBtn);
    topActions->addWidget(newCard, 2);

    auto openPdfBtn = new QPushButton(QIcon(":/images/toolbar/documents.png"), tr("  Open PDF / file"), this);
    openPdfBtn->setObjectName("pdfBtn");
    openPdfBtn->setIconSize(QSize(24, 24));
    connect(openPdfBtn, &QPushButton::clicked, this, &UBAndroidStartScreen::onOpenPdf);
    topActions->addWidget(openPdfBtn, 1);

    root->addLayout(topActions);

    // Recent projects section
    auto recentTitle = new QLabel(tr("Recent projects"), this);
    recentTitle->setObjectName("sectionHeader");
    root->addWidget(recentTitle);

    auto scroll = new QScrollArea(this);
    scroll->setWidgetResizable(true);
    scroll->setFrameShape(QFrame::NoFrame);
    scroll->setHorizontalScrollBarPolicy(Qt::ScrollBarAlwaysOff);
    scroll->setStyleSheet("QScrollArea { background: transparent; border: none; }");
    QScroller::grabGesture(scroll->viewport(), QScroller::LeftMouseButtonGesture);

    mCardsContainer = new QWidget(scroll);
    mCardsContainer->setStyleSheet("background: transparent;");
    mCardsGrid = new QGridLayout(mCardsContainer);
    mCardsGrid->setContentsMargins(0, 4, 0, 12);
    mCardsGrid->setSpacing(14);
    mCardsGrid->setAlignment(Qt::AlignTop | Qt::AlignLeft);
    scroll->setWidget(mCardsContainer);
    root->addWidget(scroll, 1);

    populateRecentProjects();

    if (parent)
    {
        setGeometry(parent->geometry());
    }
    else if (QScreen* s = screen())
    {
        setGeometry(s->geometry());
    }
}

void UBAndroidStartScreen::populateRecentProjects()
{
    const QList<ProjectEntry> projects = collectRecentBoardProjects();

    if (projects.isEmpty())
    {
        auto empty = new QLabel(tr("No recent board projects yet. Create a new project above or open a PDF."), mCardsContainer);
        empty->setStyleSheet("color: #8894a8; font-size: 15px; padding: 24px 8px;");
        empty->setWordWrap(true);
        mCardsGrid->addWidget(empty, 0, 0);
        return;
    }

    const int screenW = parentWidget() ? parentWidget()->width() : 1024;
    const int cols = qBound(2, screenW / 240, 5);
    const QSize thumbSize(200, 126);

    for (int i = 0; i < projects.size(); ++i)
    {
        const ProjectEntry& entry = projects.at(i);

        auto card = new QFrame(mCardsContainer);
        card->setProperty("projectCard", true);
        card->setFixedSize(220, 196);

        auto cardLayout = new QVBoxLayout(card);
        cardLayout->setContentsMargins(10, 10, 10, 10);
        cardLayout->setSpacing(6);

        auto thumbLabel = new QLabel(card);
        thumbLabel->setFixedSize(thumbSize);
        thumbLabel->setAlignment(Qt::AlignCenter);
        thumbLabel->setStyleSheet("background: #ffffff; border-radius: 7px;");
        thumbLabel->setPixmap(extractUbzThumbnail(entry.filePath, thumbSize));
        cardLayout->addWidget(thumbLabel, 0, Qt::AlignCenter);

        auto nameLabel = new QLabel(entry.name, card);
        nameLabel->setStyleSheet("color: #f0f4fa; font-size: 14px; font-weight: 600;");
        nameLabel->setWordWrap(false);
        cardLayout->addWidget(nameLabel);

        auto dateLabel = new QLabel(entry.lastModified.toString("dd/MM/yyyy HH:mm"), card);
        dateLabel->setStyleSheet("color: #8c98ab; font-size: 12px;");
        cardLayout->addWidget(dateLabel);

        // Transparent clickable overlay covering the entire card for easy finger taps.
        auto overlay = new QPushButton(card);
        overlay->setProperty("cardOverlay", true);
        overlay->setGeometry(0, 0, card->width(), card->height());
        overlay->raise();
        const QString path = entry.filePath;
        connect(overlay, &QPushButton::clicked, this, [this, path]() {
            mChoice = Choice::OpenProject;
            mSelectedFilePath = path;
            accept();
        });

        mCardsGrid->addWidget(card, i / cols, i % cols);
    }
}

void UBAndroidStartScreen::onCreateProject()
{
    QString name = mNameEdit->text().trimmed();
    if (name.isEmpty())
    {
        name = tr("Project") + " " + QDateTime::currentDateTime().toString("yyyy-MM-dd HH-mm");
    }
    name.replace('/', '-').replace('\\', '-');
    if (!name.endsWith(QLatin1String(".ubz"), Qt::CaseInsensitive))
    {
        name += QStringLiteral(".ubz");
    }

    mChoice = Choice::NewProject;
    mSelectedFilePath = projectsDirectory() + QStringLiteral("/") + name;
    accept();
}

void UBAndroidStartScreen::onOpenPdf()
{
    mChoice = Choice::OpenPdf;
    mSelectedFilePath.clear();
    accept();
}
