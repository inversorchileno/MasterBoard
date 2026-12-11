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

#pragma once

#include <QDialog>
#include <QString>

class QGridLayout;
class QLineEdit;
class QWidget;

/**
 * @brief Full-screen start hub for Android tablets (Samsung Notes style):
 * lets the user create a named new project (.ubz), reopen one of the last
 * 10 board projects with a visual thumbnail preview, or open a PDF.
 */
class UBAndroidStartScreen : public QDialog
{
    Q_OBJECT

public:
    enum class Choice
    {
        None,
        NewProject,
        OpenProject,
        OpenPdf
    };

    explicit UBAndroidStartScreen(QWidget* parent = nullptr);

    Choice choice() const { return mChoice; }
    QString selectedFilePath() const { return mSelectedFilePath; }

    /** @brief Default folder where Android .ubz projects are saved. */
    static QString projectsDirectory();

private:
    void populateRecentProjects();
    void onCreateProject();
    void onOpenPdf();

    Choice mChoice{Choice::None};
    QString mSelectedFilePath;
    QLineEdit* mNameEdit{nullptr};
    QWidget* mCardsContainer{nullptr};
    QGridLayout* mCardsGrid{nullptr};
};
