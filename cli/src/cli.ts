import { Command } from 'commander';
import { scanCommand } from './commands/scan.js';
import { uploadCommand } from './commands/upload.js';
import { deleteCommand } from './commands/delete.js';

const VERSION = '0.1.0';

const program = new Command();

program
  .name('shellwrap')
  .description('Analyze your shell history and generate year-end terminal stats cards')
  .version(VERSION, '-v, --version', 'Show version number');

program.addCommand(scanCommand);
program.addCommand(uploadCommand);
program.addCommand(deleteCommand);

program.parse();
