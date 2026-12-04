using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Text;
using System.Text.RegularExpressions;
using System.Windows.Forms;

internal static class PortableLauncher
{
    private const string Title = "Tatu Wallet";

    [STAThread]
    private static int Main(string[] args)
    {
        try
        {
            var start = PowerShell(args);
#if CONSOLE
            using (var worker = Process.Start(start))
            {
                worker.WaitForExit();
                return worker.ExitCode;
            }
#else
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            return RunGraphical(start);
#endif
        }
        catch (Exception error)
        {
#if CONSOLE
            Console.Error.WriteLine("Falha ao iniciar o Tatu Wallet: " + error.Message);
#else
            MessageBox.Show("Falha ao iniciar o Tatu Wallet.\n\n" + error.Message +
                "\n\nConfira a extração e consulte LEIA-ME.txt.", Title, MessageBoxButtons.OK, MessageBoxIcon.Error);
#endif
            return 10;
        }
    }

    private static ProcessStartInfo PowerShell(string[] args)
    {
        string root = AppDomain.CurrentDomain.BaseDirectory;
        string script = Path.Combine(root, "launcher", "start-tatuwallet.ps1");
        if (!File.Exists(script))
            throw new FileNotFoundException("Script ausente na distribuição: " + script);

#if CONSOLE
        const string mode = "Console";
#else
        const string mode = "Graphical";
#endif
        string powerShellHome = Path.Combine(Environment.SystemDirectory, "WindowsPowerShell", "v1.0");
        var start = new ProcessStartInfo
        {
            FileName = Path.Combine(powerShellHome, "powershell.exe"),
            Arguments = "-NoLogo -NoProfile -NonInteractive -File " + Quote(script) + " -Mode " + mode +
                " " + string.Join(" ", args.Select(Quote)),
            // Keep the caller's working directory for relative overrides.
            WorkingDirectory = Environment.CurrentDirectory,
            UseShellExecute = false
        };
        // Use the inbox modules even when launched from PowerShell 7 or a customized shell.
        start.EnvironmentVariables["PSModulePath"] = Path.Combine(powerShellHome, "Modules");
        start.EnvironmentVariables.Remove("TATUWALLET_LAUNCHER_STATUS");
        return start;
    }

    private static string Quote(string argument)
    {
        // Escape quotes and trailing backslashes for Windows argv parsing.
        return "\"" + Regex.Replace(argument, @"(\\*)(""|\z)", match =>
            new string('\\', match.Groups[1].Length * 2) +
            (match.Groups[2].Value == "\"" ? "\\\"" : "")) + "\"";
    }

#if !CONSOLE
    private static int RunGraphical(ProcessStartInfo start)
    {
        string statusPath = Path.Combine(Path.GetTempPath(), "TatuWallet-" + Guid.NewGuid().ToString("N") + ".status");
        using (File.Open(statusPath, FileMode.CreateNew)) { }
        try
        {
            start.EnvironmentVariables["TATUWALLET_LAUNCHER_STATUS"] = statusPath;
            // A hidden real console remains available for the Anvil lifecycle helpers.
            start.WindowStyle = ProcessWindowStyle.Hidden;
            using (var form = new Form())
            using (var timer = new Timer { Interval = 200 })
            using (var icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath))
            {
                form.Text = Title;
                form.Icon = icon;
                form.StartPosition = FormStartPosition.CenterScreen;
                form.ClientSize = new Size(510, 155);
                form.FormBorderStyle = FormBorderStyle.FixedDialog;
                form.ControlBox = false;
                form.BackColor = Color.FromArgb(25, 18, 40);

                var heading = new Label { Text = Title, ForeColor = Color.White, Font = new Font("Segoe UI", 17),
                    Location = new Point(81, 21), AutoSize = true };
                var message = new Label { Text = "Preparando o ambiente local…", ForeColor = Color.White,
                    Location = new Point(24, 78), Size = new Size(462, 48) };
                using (var mascot = icon.ToBitmap())
                {
                    form.Controls.Add(new PictureBox { Image = mascot, Location = new Point(25, 18),
                        Size = new Size(46, 46), SizeMode = PictureBoxSizeMode.Zoom });
                    form.Controls.Add(heading);
                    form.Controls.Add(message);

                    string log = null;
                    string failure = null;
                    int read = 0;
                    int exitCode = 10;
                    using (var worker = Process.Start(start))
                    {
                        form.FormClosing += (sender, args) =>
                        {
                            if (args.CloseReason == CloseReason.UserClosing && !worker.HasExited)
                                args.Cancel = true;
                        };
                        timer.Tick += (sender, args) =>
                        {
                            try
                            {
                                string[] lines;
                                using (var stream = File.Open(statusPath, FileMode.Open, FileAccess.Read, FileShare.ReadWrite))
                                using (var reader = new StreamReader(stream, Encoding.UTF8))
                                    lines = reader.ReadToEnd().Split('\n');
                                for (; read < lines.Length - 1; read++)
                                {
                                    string line = lines[read].TrimEnd('\r');
                                    if (line.StartsWith("log|")) log = line.Substring(4);
                                    else if (line.StartsWith("error|")) failure = line.Substring(6);
                                    else if (line.StartsWith("status|")) message.Text = line.Substring(7);
                                    else if (line == "handoff") form.Hide();
                                }
                            }
                            catch (IOException) { /* Retry if PowerShell is writing the file. */ }
                            if (!worker.HasExited) return;
                            exitCode = worker.ExitCode;
                            timer.Stop();
                            form.Close();
                        };
                        timer.Start();
                        Application.Run(form);
                    }
                    if (exitCode != 0)
                    {
                        string details = failure ?? "A execução foi interrompida. Confira a política vigente do PowerShell " +
                            "e execute Iniciar-TatuWallet.bat pelo terminal para obter o diagnóstico.";
                        if (log != null) details += "\n\nLog: " + log;
                        MessageBox.Show(details + "\n\nCódigo de saída: " + exitCode, Title,
                            MessageBoxButtons.OK, MessageBoxIcon.Error);
                    }
                    return exitCode;
                }
            }
        }
        finally
        {
            try { File.Delete(statusPath); }
            catch (IOException) { /* The file contains only startup messages and the log path. */ }
            catch (UnauthorizedAccessException) { }
        }
    }
#endif
}
