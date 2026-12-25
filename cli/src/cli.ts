import { Command } from 'commander';

const VERSION = '0.1.0';

const program = new Command();

program
  .name('shellwrap')
  .description('Analyze your shell history and generate year-end terminal stats cards')
  .version(VERSION, '-v, --version', 'Show version number');

program.parse();
