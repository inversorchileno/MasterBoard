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

#include "UBKeyboardPalette.h"

void UBKeyboardButton::sendUnicodeSymbol(KEYCODE keycode)
{
    Q_UNUSED(keycode);
}

void UBKeyboardButton::sendControlSymbol(int nSymbol)
{
    Q_UNUSED(nSymbol);
}

void UBKeyboardPalette::createCtrlButtons()
{
    ctrlButtons = new UBKeyboardButton*[9];
    for (int i = 0; i < 9; ++i)
    {
        ctrlButtons[i] = nullptr;
    }
}

void UBKeyboardPalette::checkLayout()
{
}

void UBKeyboardPalette::onActivated(bool activated)
{
    Q_UNUSED(activated);
}

void UBKeyboardPalette::onLocaleChanged(UBKeyboardLocale* locale)
{
    Q_UNUSED(locale);
}
