//! Notification du système quand un appareil est branché alors que la
//! fenêtre n'est pas au premier plan.

use cablepulse_model::Device;

use crate::prefs::Lang;

/// Titre et texte pour un appareil qui vient d'être branché.
pub fn plugged(device: &Device, lang: Lang) -> (String, String) {
    let name = device.display_name();
    let french = lang == Lang::Fr;
    let title = if french {
        format!("Branché : {name}")
    } else {
        format!("Plugged in: {name}")
    };
    let speed = device.speed.map(|s| s.value);
    let max = device.max_speed.map(|s| s.value);
    let text = match (speed, max) {
        _ if device.problem.is_some() => {
            if french {
                "La connexion pose problème. Ouvrez CablePulse pour le détail.".to_owned()
            } else {
                "There is a connection problem. Open CablePulse for details.".to_owned()
            }
        }
        (Some(speed), Some(max)) if speed.mbps() < max.mbps() => {
            if french {
                format!(
                    "Plus lent que prévu : {} au lieu de {}. Le câble ou la prise le ralentit.",
                    speed.short(),
                    max.short()
                )
            } else {
                format!(
                    "Slower than expected: {} instead of {}. The cable or the port slows it down.",
                    speed.short().replace(',', "."),
                    max.short().replace(',', ".")
                )
            }
        }
        (Some(speed), _) => {
            if french {
                format!("Vitesse : {}.", speed.short())
            } else {
                format!("Speed: {}.", speed.short().replace(',', "."))
            }
        }
        _ => String::new(),
    };
    (title, text)
}

/// Affiche la notification, sans bloquer. Un échec est sans conséquence.
pub fn show(title: String, text: String) {
    std::thread::spawn(move || display(&title, &text));
}

#[cfg(not(windows))]
fn display(title: &str, text: &str) {
    // `--` : un nom d'appareil qui commence par un tiret n'est pas une option.
    if let Ok(mut child) = std::process::Command::new("notify-send")
        .args(["--app-name=CablePulse", "--", title, text])
        .stdout(std::process::Stdio::null())
        .stderr(std::process::Stdio::null())
        .spawn()
    {
        let _ = child.wait();
    }
}

/// Windows montre l'infobulle d'une icône de la zone de notification comme
/// une notification ordinaire. L'icône ne reste que le temps de l'affichage.
#[cfg(windows)]
fn display(title: &str, text: &str) {
    use windows_sys::Win32::System::LibraryLoader::GetModuleHandleW;
    use windows_sys::Win32::UI::Shell::{
        NIF_ICON, NIF_INFO, NIF_TIP, NIIF_INFO, NIM_ADD, NIM_DELETE, NOTIFYICONDATAW,
        Shell_NotifyIconW,
    };
    use windows_sys::Win32::UI::WindowsAndMessaging::{
        CreateWindowExW, DestroyWindow, DispatchMessageW, HWND_MESSAGE, LoadIconW, MSG, PM_REMOVE,
        PeekMessageW,
    };

    /// Copie tronquée, toujours terminée par un zéro.
    fn copy(text: &str, buffer: &mut [u16]) {
        let last = buffer.len() - 1;
        for (slot, unit) in buffer[..last].iter_mut().zip(text.encode_utf16()) {
            *slot = unit;
        }
    }
    let class: Vec<u16> = "STATIC\0".encode_utf16().collect();

    // SAFETY: la fenêtre, invisible, est créée, utilisée et détruite dans ce
    // fil ; la structure est entièrement initialisée (zéros puis champs).
    unsafe {
        let module = GetModuleHandleW(std::ptr::null());
        let window = CreateWindowExW(
            0,
            class.as_ptr(),
            std::ptr::null(),
            0,
            0,
            0,
            0,
            0,
            HWND_MESSAGE,
            std::ptr::null_mut(),
            module,
            std::ptr::null(),
        );
        if window.is_null() {
            return;
        }
        let mut data: NOTIFYICONDATAW = std::mem::zeroed();
        data.cbSize = size_of::<NOTIFYICONDATAW>() as u32;
        data.hWnd = window;
        data.uID = 1;
        data.uFlags = NIF_ICON | NIF_TIP | NIF_INFO;
        // L'icône de l'exécutable (ressource n° 1, voir build.rs).
        data.hIcon = LoadIconW(module, std::ptr::without_provenance(1));
        data.dwInfoFlags = NIIF_INFO;
        copy("CablePulse", &mut data.szTip);
        copy(title, &mut data.szInfoTitle);
        copy(text, &mut data.szInfo);
        if Shell_NotifyIconW(NIM_ADD, &data) != 0 {
            let end = std::time::Instant::now() + std::time::Duration::from_secs(8);
            let mut message: MSG = std::mem::zeroed();
            while std::time::Instant::now() < end {
                while PeekMessageW(&mut message, window, 0, 0, PM_REMOVE) != 0 {
                    DispatchMessageW(&message);
                }
                std::thread::sleep(std::time::Duration::from_millis(100));
            }
            Shell_NotifyIconW(NIM_DELETE, &data);
        }
        DestroyWindow(window);
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use cablepulse_model::{Source, Sourced, Speed};

    #[test]
    fn slow_devices_are_announced_in_both_languages() {
        let sourced = |value| {
            Some(Sourced {
                value,
                source: Source::Negotiated,
            })
        };
        let device = Device {
            product: Some("SSD".to_owned()),
            speed: sourced(Speed::High),
            max_speed: sourced(Speed::Gen2x1),
            ..Device::default()
        };
        let (title, text) = plugged(&device, Lang::Fr);
        assert_eq!(title, "Branché : SSD");
        assert!(text.starts_with("Plus lent que prévu : 480 Mb/s au lieu de 10 Gb/s."));
        let (title, text) = plugged(&device, Lang::En);
        assert_eq!(title, "Plugged in: SSD");
        assert!(text.starts_with("Slower than expected: 480 Mb/s instead of 10 Gb/s."));
    }
}
